package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces.JetonAcces;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ChangementEcoleService}. */
@Service
@Transactional
class ChangementEcoleServiceImpl implements ChangementEcoleService {

  private static final String ENTITE = "Utilisateur";

  private final SessionUtilisateurRepository sessions;
  private final EcoleService ecoles;
  private final EmetteurJetonAcces emetteur;
  private final AuditService audit;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  ChangementEcoleServiceImpl(SessionUtilisateurRepository sessions, EcoleService ecoles,
      EmetteurJetonAcces emetteur, AuditService audit, SecuriteProprietes proprietes) {
    this(sessions, ecoles, emetteur, audit, proprietes, Clock.systemUTC());
  }

  ChangementEcoleServiceImpl(SessionUtilisateurRepository sessions, EcoleService ecoles,
      EmetteurJetonAcces emetteur, AuditService audit, SecuriteProprietes proprietes,
      Clock horloge) {
    this.sessions = sessions;
    this.ecoles = ecoles;
    this.emetteur = emetteur;
    this.audit = audit;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  @Override
  public JetonAcces changer(Long utilisateurId, Long sessionId, Long ecoleId) {
    SessionUtilisateur session = sessions.findById(sessionId)
        .filter(s -> s.getUtilisateur().getId().equals(utilisateurId))
        .filter(s -> s.estActive(LocalDateTime.now(horloge), proprietes.inactiviteMax(),
            proprietes.dureeMaxSession()))
        .orElseThrow(EchecAuthentificationException::sessionRevoquee);
    Utilisateur utilisateur = session.getUtilisateur();
    InfosEcole cible = EcolesAccessibles.liste(utilisateur, ecoles).stream()
        .filter(e -> e.id().equals(ecoleId))
        .findFirst()
        .orElseThrow(() -> new RegleMetierException("ECOLE_INACCESSIBLE",
            "Ce compte n'a pas accès à cette école."));
    Long precedente = session.getEcoleId();
    if (!Objects.equals(precedente, ecoleId)) {
      session.changerEcole(ecoleId);
      utilisateur.choisirEcole(ecoleId);
      String resume = "Session " + sessionId + " : école " + cible.sigle();
      journaliserDans(precedente, utilisateur, "ECOLE_QUITTEE", resume);
      journaliserDans(ecoleId, utilisateur, "ECOLE_CHOISIE", resume);
    }
    return emetteur.emettre(utilisateur, session, horloge.instant());
  }

  private void journaliserDans(Long ecole, Utilisateur utilisateur, String action, String resume) {
    if (ecole == null) {
      return;
    }
    ContexteEcole.executerPour(ecole, () -> {
      audit.journaliserPour(utilisateur.getId(), action, ENTITE, utilisateur.getId(), resume);
      return null;
    });
  }
}
