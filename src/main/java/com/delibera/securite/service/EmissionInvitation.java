package com.delibera.securite.service;

import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lien d'acceptation d'une invitation dans une école (décision 0044) : 7 jours, usage unique. Un
 * nouveau lien annule les précédents de la même école. Le jeton n'apparaît que dans le courriel.
 */
@Component
public class EmissionInvitation {

  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final NotificationService notifications;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  public EmissionInvitation(JetonUtilisateurRepository jetons, EcoleService ecoles,
      NotificationService notifications, SecuriteProprietes proprietes) {
    this(jetons, ecoles, notifications, proprietes, Clock.systemUTC());
  }

  EmissionInvitation(JetonUtilisateurRepository jetons, EcoleService ecoles,
      NotificationService notifications, SecuriteProprietes proprietes, Clock horloge) {
    this.jetons = jetons;
    this.ecoles = ecoles;
    this.notifications = notifications;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  /** Annule les liens précédents de l'école et met en file le courriel d'invitation. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void emettre(Utilisateur utilisateur, Long ecoleId) {
    revoquer(utilisateur, ecoleId);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    String jeton = JetonsAleatoires.nouveau();
    LocalDateTime expireLe = maintenant.plus(TypeJeton.INVITATION.validiteParDefaut());
    jetons.save(JetonUtilisateur.invitation(utilisateur, ecoleId,
        JetonsAleatoires.empreinte(jeton), expireLe));

    Optional<InfosEcole> ecole = ecoles.infos(ecoleId);
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", utilisateur.getPrenom() + " " + utilisateur.getNom());
    variables.put("email", utilisateur.getEmail());
    variables.put("lien", LiensClient.versEcole(proprietes, ecoles.code(ecoleId),
        "/invitation?jeton=" + jeton));
    variables.put("dateLimite", FormatDates.dateHeure(expireLe, zone));
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    ContexteEcole.executerPour(ecoleId, () -> {
      notifications.envoyer(new DemandeCourriel(utilisateur.getEmail(),
          TypeCourriel.INVITATION_ECOLE, variables));
      return null;
    });
  }

  /** Annule les liens d'invitation encore ouverts du compte pour cette école. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void revoquer(Utilisateur utilisateur, Long ecoleId) {
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(), TypeJeton.INVITATION)
        .stream()
        .filter(j -> ecoleId.equals(j.getEcoleId()))
        .forEach(JetonUtilisateur::revoquer);
  }
}
