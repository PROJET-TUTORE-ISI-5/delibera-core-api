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
 * Lien d'activation d'un compte (72 h, usage unique) : amorçage (décision 0003), création d'un
 * compte et renvoi du lien (CU12), mot de passe oublié sur un compte non activé (CU18).
 *
 * <p>Un nouveau lien annule les précédents. Le jeton n'apparaît que dans le courriel, chiffré
 * tant qu'il attend l'envoi (M10) ; jamais dans les journaux.
 */
@Component
public class EmissionLienActivation {

  private final JetonUtilisateurRepository jetons;
  private final EcoleService ecoles;
  private final NotificationService notifications;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;

  @Autowired
  public EmissionLienActivation(JetonUtilisateurRepository jetons, EcoleService ecoles,
      NotificationService notifications, SecuriteProprietes proprietes) {
    this(jetons, ecoles, notifications, proprietes, Clock.systemUTC());
  }

  EmissionLienActivation(JetonUtilisateurRepository jetons, EcoleService ecoles,
      NotificationService notifications, SecuriteProprietes proprietes, Clock horloge) {
    this.jetons = jetons;
    this.ecoles = ecoles;
    this.notifications = notifications;
    this.proprietes = proprietes;
    this.horloge = horloge;
  }

  /** Annule les liens précédents du compte et met en file un courriel avec un nouveau lien. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void emettre(Utilisateur utilisateur) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(), TypeJeton.ACTIVATION)
        .forEach(JetonUtilisateur::revoquer);
    String jeton = JetonsAleatoires.nouveau();
    LocalDateTime expireLe = maintenant.plus(TypeJeton.ACTIVATION.validiteParDefaut());
    jetons.save(new JetonUtilisateur(utilisateur, TypeJeton.ACTIVATION,
        JetonsAleatoires.empreinte(jeton), expireLe));

    Optional<InfosEcole> ecole = ecoles.infos(utilisateur.getEcoleId());
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", utilisateur.getPrenom() + " " + utilisateur.getNom());
    variables.put("email", utilisateur.getEmail());
    variables.put("lien", LiensClient.pour(proprietes, utilisateur.estAdministrateurPlateforme(),
        ecoles.code(utilisateur.getEcoleId()), "/activation?jeton=" + jeton));
    variables.put("dateLimite", FormatDates.dateHeure(expireLe, zone));
    variables.put("doubleAuthentification",
        ecole.map(InfosEcole::doubleAuthentification).orElse(false));
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    ContexteEcole.executerPour(utilisateur.getEcoleId(), () -> {
      notifications.envoyer(new DemandeCourriel(utilisateur.getEmail(), TypeCourriel.ACTIVATION,
          variables));
      return null;
    });
  }

  /** Indique si le compte a encore un lien d'activation utilisable. */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean aUnLienValide(Utilisateur utilisateur) {
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    return jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
        TypeJeton.ACTIVATION).stream().anyMatch(j -> j.estValide(maintenant));
  }
}
