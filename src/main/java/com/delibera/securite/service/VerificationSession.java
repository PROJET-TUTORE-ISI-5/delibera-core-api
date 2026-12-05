package com.delibera.securite.service;

import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Début de l'algorithme A8, à chaque requête authentifiée : la session du jeton d'accès doit être
 * ouverte (ni révoquée, ni inactive depuis 30 min, ni plus vieille que 12 h), le compte actif et
 * son école active. La requête compte alors comme activité de la session.
 */
@Service
public class VerificationSession {

  private final SessionUtilisateurRepository sessions;
  private final EcoleService ecoles;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  public VerificationSession(SessionUtilisateurRepository sessions, EcoleService ecoles,
      SecuriteProprietes proprietes) {
    this(sessions, ecoles, proprietes, Clock.systemUTC());
  }

  VerificationSession(SessionUtilisateurRepository sessions, EcoleService ecoles,
      SecuriteProprietes proprietes, Clock horloge) {
    this.sessions = sessions;
    this.ecoles = ecoles;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  /**
   * Vérifie la session du jeton d'accès et note l'activité.
   *
   * @throws EchecAuthentificationException {@code SESSION_EXPIREE} ou {@code SESSION_REVOQUEE}
   */
  @Transactional(noRollbackFor = EchecAuthentificationException.class)
  public void verifier(Long sessionId, Long utilisateurId) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    SessionUtilisateur session = sessions.findById(sessionId)
        .filter(s -> s.getUtilisateur().getId().equals(utilisateurId))
        .orElseThrow(EchecAuthentificationException::sessionRevoquee);
    if (session.isRevoquee()) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    if (!session.estActive(maintenant, proprietes.inactiviteMax(), proprietes.dureeMaxSession())) {
      throw EchecAuthentificationException.sessionExpiree();
    }
    Utilisateur utilisateur = session.getUtilisateur();
    if (!utilisateur.isActif() || (!utilisateur.estAdministrateurPlateforme()
        && !ecoles.estActive(utilisateur.getEcoleId()))) {
      session.revoquer();
      throw EchecAuthentificationException.sessionRevoquee();
    }
    sessions.enregistrerActivite(sessionId, maintenant);
  }
}
