package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.AffectationRole;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.CompteCourant.Affectation;
import com.delibera.securite.service.CompteCourant.DoubleAuthentification;
import com.delibera.securite.service.CompteCourant.Perimetre;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation de {@link MonCompteService}.
 *
 * <p>Les refus ({@link ExceptionMetier}) des actions n'annulent pas la transaction : un échec
 * compté et un verrouillage sont enregistrés avec la réponse d'erreur. Chaque action ne modifie le
 * compte qu'après toutes ses vérifications.
 */
@Service
@Transactional(readOnly = true)
class MonCompteServiceImpl implements MonCompteService {

  private static final String ENTITE = "Utilisateur";
  private static final String EMETTEUR_TOTP = "Délibéra";

  private final UtilisateurRepository utilisateurs;
  private final SessionUtilisateurRepository sessions;
  private final EcoleService ecoles;
  private final ReferentielService referentiel;
  private final PasswordEncoder encodeur;
  private final PolitiqueMotDePasse politique;
  private final ChiffrementAes chiffrement;
  private final AuditService audit;
  private final CompteurEchecs echecs;
  private final SecuriteProprietes proprietes;
  private final AppartenanceJury jurys;
  private final Clock horloge;

  /** Services dont « Mon compte » se sert pour ses actions. */
  record Dependances(SessionUtilisateurRepository sessions, JetonUtilisateurRepository jetons,
      PasswordEncoder encodeur, PolitiqueMotDePasse politique, ChiffrementAes chiffrement,
      AuditService audit, NotificationService notifications, AppartenanceJury jurys) {}

  @Autowired
  MonCompteServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      ReferentielService referentiel, SecuriteProprietes proprietes,
      SessionUtilisateurRepository sessions, JetonUtilisateurRepository jetons,
      PasswordEncoder encodeur, PolitiqueMotDePasse politique, ChiffrementAes chiffrement,
      AuditService audit, NotificationService notifications, AppartenanceJury jurys) {
    this(utilisateurs, ecoles, referentiel, proprietes, new Dependances(sessions, jetons,
        encodeur, politique, chiffrement, audit, notifications, jurys), Clock.systemUTC());
  }

  MonCompteServiceImpl(UtilisateurRepository utilisateurs, EcoleService ecoles,
      ReferentielService referentiel, SecuriteProprietes proprietes, Dependances dependances,
      Clock horloge) {
    this.utilisateurs = utilisateurs;
    this.ecoles = ecoles;
    this.referentiel = referentiel;
    this.proprietes = proprietes;
    this.sessions = dependances.sessions();
    this.encodeur = dependances.encodeur();
    this.politique = dependances.politique();
    this.chiffrement = dependances.chiffrement();
    this.audit = dependances.audit();
    this.echecs = new CompteurEchecs(dependances.jetons(), ecoles, dependances.audit(),
        dependances.notifications(), proprietes);
    this.jurys = dependances.jurys();
    this.horloge = horloge;
  }

  @Override
  public CompteCourant lire(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    Long ecoleActive = ecoleActive(utilisateur);
    Optional<InfosEcole> ecole = ecoles.infos(ecoleActive);
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    List<AffectationRole> valides = utilisateur.affectationsValides(
        LocalDate.ofInstant(horloge.instant(), zone), ecoleActive);

    List<Affectation> roles = valides.stream()
        .sorted(Comparator.comparing((AffectationRole a) -> a.getRole().getLibelle())
            .thenComparing(a -> a.getTypePerimetre().ordinal()))
        .map(a -> new Affectation(a.getRole().getCode(), a.getRole().getLibelle(),
            perimetre(a, ecole), a.getDateDebut(), a.getDateFin()))
        .toList();
    List<String> permissions = valides.stream()
        .flatMap(a -> a.getRole().getPermissions().stream())
        .map(Permission::getCode)
        .distinct()
        .sorted()
        .toList();
    // Exigée si l'une des écoles accessibles l'exige (décision 0044)
    boolean exigee = !utilisateur.estAdministrateurPlateforme()
        && EcolesAccessibles.liste(utilisateur, ecoles).stream()
            .anyMatch(InfosEcole::doubleAuthentification);

    return new CompteCourant(utilisateur.getId(), utilisateur.getPrenom(), utilisateur.getNom(),
        utilisateur.getEmail(), instant(utilisateur.getCreeLe()),
        ecole.map(this::ecoleDuCompte).orElse(null),
        utilisateur.estAdministrateurPlateforme(), roles, permissions,
        jurys.designations(utilisateur.getId()),
        instant(utilisateur.getMotDePasseModifieLe()),
        new DoubleAuthentification(exigee, instant(utilisateur.getTotpEnregistreLe())),
        EcolesAccessibles.liste(utilisateur, ecoles).stream()
            .filter(e -> !e.id().equals(ecoleActive))
            .map(this::ecoleDuCompte)
            .toList());
  }

  /** École du compte, avec son code et l'adresse de son espace web (décision 0053). */
  private CompteCourant.Ecole ecoleDuCompte(InfosEcole e) {
    Optional<String> code = ecoles.code(e.id());
    return new CompteCourant.Ecole(e.id(), e.nom(), e.sigle(), code.orElse(null),
        LiensClient.adresseEcole(proprietes, code).orElse(null));
  }

  // --- Mot de passe ---

  @Override
  @Transactional(noRollbackFor = ExceptionMetier.class)
  public void changerMotDePasse(Long utilisateurId, Long sessionCourante,
      String motDePasseActuel, String nouveauMotDePasse) {
    Utilisateur utilisateur = compte(utilisateurId);
    LocalDateTime maintenant = maintenant();
    exigerNonVerrouille(utilisateur, maintenant);
    if (motDePasseActuel == null || utilisateur.getMotDePasseHache() == null
        || !encodeur.matches(motDePasseActuel, utilisateur.getMotDePasseHache())) {
      journaliser(utilisateur, "CONNEXION_ECHOUEE", "Mot de passe actuel incorrect (Mon compte)");
      if (echecs.compter(utilisateur, maintenant)) {
        throw EchecAuthentificationException.compteVerrouille(utilisateur.getVerrouilleJusqua());
      }
      throw new RegleMetierException("MOT_DE_PASSE_ACTUEL_INCORRECT",
          "Le mot de passe actuel est incorrect.");
    }
    politique.exigerConforme(nouveauMotDePasse, utilisateur);
    utilisateur.changerMotDePasse(encodeur.encode(nouveauMotDePasse), maintenant);
    utilisateur.reinitialiserEchecs();
    int fermees = revoquerAutres(utilisateurId, sessionCourante);
    journaliser(utilisateur, "MOT_DE_PASSE_CHANGE",
        "Depuis « Mon compte » ; " + fermees + " autre(s) session(s) fermée(s)");
  }

  // --- Application d'authentification ---

  @Override
  @Transactional(noRollbackFor = ExceptionMetier.class)
  public EnrolementTotp demarrerChangementApplication(Long utilisateurId, String codeActuel) {
    Utilisateur utilisateur = compte(utilisateurId);
    if (!utilisateur.aSecretTotp()) {
      throw new ConflitException("AUCUNE_APPLICATION_AUTHENTIFICATION",
          "Aucune application d'authentification n'est enregistrée pour ce compte.");
    }
    exigerNonVerrouille(utilisateur, maintenant());
    exigerCode(utilisateur, utilisateur.getSecretTotpChiffre(), codeActuel);
    return nouvelleApplication(utilisateur);
  }

  @Override
  @Transactional(noRollbackFor = ExceptionMetier.class)
  public EnrolementTotp demarrerActivationApplication(Long utilisateurId) {
    Utilisateur utilisateur = compte(utilisateurId);
    if (utilisateur.aSecretTotp()) {
      throw new ConflitException("APPLICATION_DEJA_ENREGISTREE",
          "Une application d'authentification est déjà enregistrée pour ce compte.");
    }
    exigerNonVerrouille(utilisateur, maintenant());
    return nouvelleApplication(utilisateur);
  }

  private EnrolementTotp nouvelleApplication(Utilisateur utilisateur) {
    String secret = Totp.nouveauSecret();
    utilisateur.preparerSecretTotp(chiffrement.chiffrer(secret));
    String emetteur = ecoles.infos(utilisateur.getEcoleId())
        .map(ecole -> EMETTEUR_TOTP + " (" + ecole.sigle() + ")")
        .orElse(EMETTEUR_TOTP);
    return new EnrolementTotp(secret, Totp.uri(emetteur, utilisateur.getEmail(), secret));
  }

  @Override
  @Transactional(noRollbackFor = ExceptionMetier.class)
  public void confirmerChangementApplication(Long utilisateurId, String code) {
    Utilisateur utilisateur = compte(utilisateurId);
    if (utilisateur.getSecretTotpEnAttenteChiffre() == null) {
      throw EchecAuthentificationException.enrolementNonDemarre();
    }
    exigerNonVerrouille(utilisateur, maintenant());
    exigerCode(utilisateur, utilisateur.getSecretTotpEnAttenteChiffre(), code);
    boolean premiere = !utilisateur.aSecretTotp();
    utilisateur.confirmerSecretTotp(maintenant());
    utilisateur.reinitialiserEchecs();
    journaliser(utilisateur, premiere ? "APPLICATION_AUTHENTIFICATION_ENREGISTREE"
        : "APPLICATION_AUTHENTIFICATION_CHANGEE", premiere ? "Depuis « Mon compte »" : null);
  }

  // --- Sessions ---

  @Override
  public List<SessionOuverte> listerSessions(Long utilisateurId, Long sessionCourante) {
    compte(utilisateurId);
    LocalDateTime maintenant = maintenant();
    return ouvertes(utilisateurId, maintenant).stream()
        .map(s -> new SessionOuverte(s.getId(), s.getAppareil(), s.getAdresseIp(),
            instant(s.getOuverteLe()), instant(s.getDerniereActivite()), s.getCanal(),
            s.getId().equals(sessionCourante)))
        .toList();
  }

  @Override
  @Transactional
  public void fermerSession(Long utilisateurId, Long sessionId) {
    Utilisateur utilisateur = compte(utilisateurId);
    SessionUtilisateur session = ouvertes(utilisateurId, maintenant()).stream()
        .filter(s -> s.getId().equals(sessionId))
        .findFirst()
        .orElseThrow(() -> new RessourceIntrouvableException("Session", sessionId));
    session.revoquer();
    journaliser(utilisateur, "SESSION_FERMEE", "Session " + sessionId + " fermée");
  }

  @Override
  @Transactional
  public int fermerAutresSessions(Long utilisateurId, Long sessionCourante) {
    Utilisateur utilisateur = compte(utilisateurId);
    int fermees = revoquerAutres(utilisateurId, sessionCourante);
    if (fermees > 0) {
      journaliser(utilisateur, "SESSION_FERMEE", fermees + " autre(s) session(s) fermée(s)");
    }
    return fermees;
  }

  // --- Outils ---

  private Utilisateur compte(Long utilisateurId) {
    return Optional.ofNullable(utilisateurId)
        .flatMap(utilisateurs::findById)
        .orElseThrow(EchecAuthentificationException::sessionRevoquee);
  }

  /** Sessions ni révoquées, ni expirées (inactivité, durée maximale). */
  private List<SessionUtilisateur> ouvertes(Long utilisateurId, LocalDateTime maintenant) {
    return sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(utilisateurId)
        .stream()
        .filter(s -> s.estActive(maintenant, proprietes.inactiviteMax(),
            proprietes.dureeMaxSession()))
        .toList();
  }

  private int revoquerAutres(Long utilisateurId, Long sessionCourante) {
    List<SessionUtilisateur> autres =
        sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(utilisateurId)
            .stream()
            .filter(s -> !Objects.equals(s.getId(), sessionCourante))
            .toList();
    autres.forEach(SessionUtilisateur::revoquer);
    return autres.size();
  }

  /** Pendant un verrouillage, rien n'est vérifié : on ne peut pas continuer à essayer. */
  private static void exigerNonVerrouille(Utilisateur utilisateur, LocalDateTime maintenant) {
    if (utilisateur.estVerrouille(maintenant)) {
      throw EchecAuthentificationException.compteVerrouille(utilisateur.getVerrouilleJusqua());
    }
  }

  /** Code TOTP du secret donné ; un code faux compte dans les échecs du verrouillage. */
  private void exigerCode(Utilisateur utilisateur, String secretChiffre, String code) {
    if (Totp.verifier(chiffrement.dechiffrer(secretChiffre), code, horloge.instant())) {
      return;
    }
    journaliser(utilisateur, "CONNEXION_ECHOUEE", "Code TOTP incorrect (Mon compte)");
    if (echecs.compter(utilisateur, maintenant())) {
      throw EchecAuthentificationException.compteVerrouille(utilisateur.getVerrouilleJusqua());
    }
    throw EchecAuthentificationException.codeInvalide(
        utilisateur.tentativesRestantes(proprietes.maxEchecs()));
  }

  /** Journal de M1 ; jamais de mot de passe, de jeton ni de secret. */
  private void journaliser(Utilisateur utilisateur, String action, String resume) {
    audit.journaliser(action, ENTITE, utilisateur.getId(), null, resume, null, null, null);
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.now(horloge);
  }

  /** Libellé lu dans M3 pour un cycle ou un niveau (décision 0002), filtré par école. */
  private Perimetre perimetre(AffectationRole affectation, Optional<InfosEcole> ecole) {
    return new Perimetre(affectation.getTypePerimetre(), affectation.getPerimetreId(),
        LibellesPerimetres.libelle(referentiel, affectation, ecole));
  }

  private static Instant instant(LocalDateTime utc) {
    return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
  }

  /** École active de la requête (jeton, décision 0044) ; à défaut, l'école d'origine. */
  private static Long ecoleActive(Utilisateur utilisateur) {
    if (utilisateur.estAdministrateurPlateforme()) {
      return null;
    }
    return ContexteEcole.ecoleCourante()
        .filter(e -> e != ContexteEcole.AUCUNE_ECOLE)
        .orElse(utilisateur.getEcoleId());
  }
}
