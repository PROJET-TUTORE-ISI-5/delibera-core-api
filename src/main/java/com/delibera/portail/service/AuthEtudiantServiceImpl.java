package com.delibera.portail.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.portail.domaine.CompteEtudiant;
import com.delibera.portail.domaine.SessionEtudiant;
import com.delibera.portail.repository.CompteEtudiantRepository;
import com.delibera.portail.repository.SessionEtudiantRepository;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.delibera.securite.service.JetonsAleatoires;
import com.delibera.securite.service.PolitiqueMotDePasse;
import com.delibera.securite.service.SessionsEtudiants;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Connexion et sessions des étudiants (décision 0048), et leur vérification à chaque requête du
 * portail pour le filtre de M1. Mêmes durées et même verrouillage que pour le personnel.
 */
@Service
@Transactional(noRollbackFor = {EchecConnexionEtudiant.class,
    EchecAuthentificationException.class})
public class AuthEtudiantServiceImpl implements AuthEtudiantService, SessionsEtudiants {

  private final CompteEtudiantRepository comptes;
  private final SessionEtudiantRepository sessions;
  private final EcoleService ecoles;
  private final PolitiqueMotDePasse politique;
  private final PasswordEncoder encodeur;
  private final JwtEncoder jwt;
  private final SecuriteProprietes proprietes;
  private final AuditService audit;
  private final EntityManager em;
  private final Clock horloge;

  @Autowired
  public AuthEtudiantServiceImpl(CompteEtudiantRepository comptes,
      SessionEtudiantRepository sessions, EcoleService ecoles, PolitiqueMotDePasse politique,
      PasswordEncoder encodeur, JwtEncoder jwt, SecuriteProprietes proprietes, AuditService audit,
      EntityManager em) {
    this(comptes, sessions, ecoles, politique, encodeur, jwt, proprietes, audit, em,
        Clock.systemUTC());
  }

  AuthEtudiantServiceImpl(CompteEtudiantRepository comptes, SessionEtudiantRepository sessions,
      EcoleService ecoles, PolitiqueMotDePasse politique, PasswordEncoder encodeur,
      JwtEncoder jwt, SecuriteProprietes proprietes, AuditService audit, EntityManager em,
      Clock horloge) {
    this.comptes = comptes;
    this.sessions = sessions;
    this.ecoles = ecoles;
    this.politique = politique;
    this.encodeur = encodeur;
    this.jwt = jwt;
    this.proprietes = proprietes;
    this.audit = audit;
    this.em = em;
    this.horloge = horloge;
  }

  @Override
  public JetonsEtudiant activer(String codeEcole, String matricule, String code,
      String motDePasse) {
    Long ecoleId = ecoles.idParCode(codeEcole).orElseThrow(EchecConnexionEtudiant::codeInvalide);
    return ContexteEcole.executerPour(ecoleId, () -> {
      LocalDateTime maintenant = LocalDateTime.now(horloge);
      CompteEtudiant compte = compteDe(matricule).orElseThrow(EchecConnexionEtudiant::codeInvalide);
      if (compte.estVerrouille(maintenant)) {
        throw EchecConnexionEtudiant.codeInvalide();
      }
      if (!compte.codeValable(JetonsAleatoires.empreinte(CodesAcces.normaliser(code)),
          maintenant)) {
        echec(compte, maintenant);
        throw EchecConnexionEtudiant.codeInvalide();
      }
      exigerEcoleActive(ecoleId);
      Etudiant etudiant = em.find(Etudiant.class, compte.getEtudiantId());
      politique.exigerConformeEtudiant(motDePasse, compte.getMotDePasseHache(), etudiant.getNom(),
          etudiant.getPrenom(), etudiant.getMatricule());
      compte.activer(encodeur.encode(motDePasse), maintenant);
      sessions.revoquerToutes(compte.getId());
      audit.journaliserPour(null, "COMPTE_ETUDIANT_ACTIVE", "Etudiant", etudiant.getId(),
          etudiant.getMatricule() + " · " + etudiant.getNomComplet());
      return ouvrir(compte, ecoleId, maintenant);
    });
  }

  @Override
  public JetonsEtudiant connecter(String codeEcole, String matricule, String motDePasse) {
    Long ecoleId = ecoles.idParCode(codeEcole)
        .orElseThrow(EchecConnexionEtudiant::identifiantsInvalides);
    return ContexteEcole.executerPour(ecoleId, () -> {
      LocalDateTime maintenant = LocalDateTime.now(horloge);
      CompteEtudiant compte = compteDe(matricule)
          .orElseThrow(EchecConnexionEtudiant::identifiantsInvalides);
      // Pendant un verrouillage, le mot de passe n'est pas vérifié, même juste.
      if (compte.estVerrouille(maintenant) || !compte.estActive()) {
        throw EchecConnexionEtudiant.identifiantsInvalides();
      }
      if (motDePasse == null || !encodeur.matches(motDePasse, compte.getMotDePasseHache())) {
        echec(compte, maintenant);
        throw EchecConnexionEtudiant.identifiantsInvalides();
      }
      exigerEcoleActive(ecoleId);
      compte.reussir(maintenant);
      return ouvrir(compte, ecoleId, maintenant);
    });
  }

  @Override
  public JetonsEtudiant renouveler(String jetonRenouvellement) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    SessionEtudiant session = jetonRenouvellement == null ? null
        : sessions.findByEmpreinteJetonRenouvellement(
            JetonsAleatoires.empreinte(jetonRenouvellement)).orElse(null);
    if (session == null || session.isRevoquee()) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    if (!session.estActive(maintenant, proprietes.inactiviteMax(), proprietes.dureeMaxSession())) {
      throw EchecAuthentificationException.sessionExpiree();
    }
    if (!ecoles.estActive(session.getEcoleId())) {
      session.revoquer();
      throw EchecAuthentificationException.sessionRevoquee();
    }
    String jeton = JetonsAleatoires.nouveau();
    session.renouveler(JetonsAleatoires.empreinte(jeton), maintenant);
    return new JetonsEtudiant(jetonAcces(session, maintenant), expireDans(session, maintenant),
        jeton);
  }

  @Override
  public void deconnecter(String jetonRenouvellement) {
    if (jetonRenouvellement != null) {
      sessions.findByEmpreinteJetonRenouvellement(JetonsAleatoires.empreinte(jetonRenouvellement))
          .ifPresent(SessionEtudiant::revoquer);
    }
  }

  @Override
  public void verifier(long sessionId, long compteId) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    SessionEtudiant session = sessions.findById(sessionId)
        .filter(s -> s.getCompteId() == compteId)
        .orElseThrow(EchecAuthentificationException::sessionRevoquee);
    if (session.isRevoquee()) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    if (!session.estActive(maintenant, proprietes.inactiviteMax(), proprietes.dureeMaxSession())) {
      throw EchecAuthentificationException.sessionExpiree();
    }
    if (!ecoles.estActive(session.getEcoleId())) {
      session.revoquer();
      throw EchecAuthentificationException.sessionRevoquee();
    }
    session.enregistrerActivite(maintenant);
  }

  private Optional<CompteEtudiant> compteDe(String matricule) {
    return matricule == null || matricule.isBlank() ? Optional.empty()
        : comptes.deMatricule(matricule.strip());
  }

  private void echec(CompteEtudiant compte, LocalDateTime maintenant) {
    compte.echouer(proprietes.maxEchecs(), proprietes.dureeVerrouillage(), maintenant);
    audit.journaliserPour(null, "CONNEXION_ETUDIANT_ECHOUEE", "Etudiant",
        compte.getEtudiantId(), null);
  }

  private void exigerEcoleActive(Long ecoleId) {
    if (!ecoles.estActive(ecoleId)) {
      throw EchecConnexionEtudiant.ecoleSuspendue();
    }
  }

  private JetonsEtudiant ouvrir(CompteEtudiant compte, Long ecoleId, LocalDateTime maintenant) {
    String jeton = JetonsAleatoires.nouveau();
    SessionEtudiant session = sessions.save(new SessionEtudiant(compte.getId(), ecoleId,
        JetonsAleatoires.empreinte(jeton), maintenant));
    return new JetonsEtudiant(jetonAcces(session, maintenant), expireDans(session, maintenant),
        jeton);
  }

  private Instant finJeton(SessionEtudiant session, LocalDateTime maintenant) {
    Instant fin = maintenant.toInstant(ZoneOffset.UTC).plus(proprietes.dureeJetonAcces());
    Instant finSession = session.finAuPlusTard(proprietes.dureeMaxSession())
        .toInstant(ZoneOffset.UTC);
    return fin.isAfter(finSession) ? finSession : fin;
  }

  private long expireDans(SessionEtudiant session, LocalDateTime maintenant) {
    return Duration.between(maintenant.toInstant(ZoneOffset.UTC), finJeton(session, maintenant))
        .toSeconds();
  }

  private String jetonAcces(SessionEtudiant session, LocalDateTime maintenant) {
    JwtClaimsSet revendications = JwtClaimsSet.builder()
        .subject(PREFIXE_SUJET + session.getCompteId())
        .issuedAt(maintenant.toInstant(ZoneOffset.UTC))
        .expiresAt(finJeton(session, maintenant))
        .claim(CLAIM_TYPE, TYPE)
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, session.getEcoleId())
        .build();
    return jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
        revendications)).getTokenValue();
  }
}
