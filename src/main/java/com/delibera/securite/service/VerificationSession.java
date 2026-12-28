package com.delibera.securite.service;

import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.domaine.Permission;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Début de l'algorithme A8, à chaque requête authentifiée : la session du jeton d'accès doit être
 * ouverte (ni révoquée, ni inactive depuis 30 min, ni plus vieille que 12 h), le compte actif et
 * son école active. La requête compte alors comme activité de la session.
 *
 * <p>Les permissions du compte sont relues en base à chaque requête (CU16 : un changement de rôle
 * s'applique dès la requête suivante) ; elles ne sont jamais lues dans le jeton.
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
   * Vérifie la session du jeton d'accès, note l'activité et renvoie les permissions du compte.
   *
   * @return codes des permissions accordées par les affectations valables aujourd'hui (fuseau de
   *     l'école), sans tenir compte du périmètre : {@code @PreAuthorize} s'en sert, et
   *     {@link ControleAccesService} contrôle ensuite le périmètre quand il est en jeu
   * @throws EchecAuthentificationException {@code SESSION_EXPIREE} ou {@code SESSION_REVOQUEE}
   */
  @Transactional(noRollbackFor = EchecAuthentificationException.class)
  public Set<String> verifier(Long sessionId, Long utilisateurId) {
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
    Long ecole = session.getEcoleId();
    if (!utilisateur.isActif() || (!utilisateur.estAdministrateurPlateforme()
        && (!utilisateur.peutTravaillerDans(ecole) || !ecoles.estActive(ecole)))) {
      session.revoquer();
      throw EchecAuthentificationException.sessionRevoquee();
    }
    sessions.enregistrerActivite(sessionId, maintenant);
    LocalDate jour = FuseauEcole.jour(ecoles, proprietes, ecole, horloge.instant());
    // Seuls les rôles de l'école active comptent (décision 0044)
    return utilisateur.affectationsValides(jour, ecole).stream()
        .flatMap(affectation -> affectation.getRole().getPermissions().stream())
        .map(Permission::getCode)
        .collect(Collectors.toUnmodifiableSet());
  }
}
