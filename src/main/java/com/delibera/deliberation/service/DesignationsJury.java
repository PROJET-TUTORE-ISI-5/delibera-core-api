package com.delibera.deliberation.service;

import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ComptesJury.CompteJury;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Date de désignation et courriel aux personnes désignées dans un jury (CU17, M10). */
@Component
class DesignationsJury {

  /** Fuseau d'une école sans fuseau connu (ne devrait pas arriver). */
  private static final String FUSEAU_PAR_DEFAUT = "Africa/Douala";

  private final EcoleService ecoles;
  private final NotificationService notifications;
  private final ComptesJury comptes;
  private final Clock horloge;

  @Autowired
  DesignationsJury(EcoleService ecoles, NotificationService notifications, ComptesJury comptes) {
    this(ecoles, notifications, comptes, Clock.systemUTC());
  }

  DesignationsJury(EcoleService ecoles, NotificationService notifications, ComptesJury comptes,
      Clock horloge) {
    this.ecoles = ecoles;
    this.notifications = notifications;
    this.comptes = comptes;
    this.horloge = horloge;
  }

  /** Date du jour dans le fuseau de l'école courante. */
  LocalDate aujourdhui() {
    return LocalDate.now(horloge.withZone(zone(ecole())));
  }

  /** Met dans la file d'envoi le courriel de désignation, dans la transaction de l'appelant. */
  void prevenir(Deliberation deliberation, MembreJury membre, CompteJury compte) {
    Optional<InfosEcole> ecole = ecole();
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", compte.nomComplet());
    variables.put("email", compte.email());
    variables.put("qualite", membre.estPresident() ? "président" : "membre");
    variables.put("president", membre.estPresident());
    variables.put("niveau", deliberation.getNiveau().getLibelle() + " ("
        + deliberation.getNiveau().getCode() + ")");
    variables.put("annee", deliberation.getAnnee().getCode());
    variables.put("lien", comptes.lienClient("/deliberations/" + deliberation.getId()));
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    notifications.envoyer(new DemandeCourriel(compte.email(), TypeCourriel.DESIGNATION_JURY,
        variables));
  }

  private Optional<InfosEcole> ecole() {
    return ContexteEcole.ecoleCourante().flatMap(ecoles::infos);
  }

  private static ZoneId zone(Optional<InfosEcole> ecole) {
    return ZoneId.of(ecole.map(InfosEcole::fuseauHoraire).orElse(FUSEAU_PAR_DEFAUT));
  }
}
