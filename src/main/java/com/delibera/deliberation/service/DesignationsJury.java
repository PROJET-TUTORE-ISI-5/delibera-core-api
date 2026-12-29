package com.delibera.deliberation.service;

import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.StatutReclamation;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.domaine.TypeNotification;
import com.delibera.notification.service.ClocheService;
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

/**
 * Date de désignation, courriel aux personnes désignées dans un jury (CU17, M10) et
 * notifications de la cloche sur la vie de la délibération (décision 0039).
 */
@Component
class DesignationsJury {

  /** Fuseau d'une école sans fuseau connu (ne devrait pas arriver). */
  private static final String FUSEAU_PAR_DEFAUT = "Africa/Douala";

  private final EcoleService ecoles;
  private final NotificationService notifications;
  private final ComptesJury comptes;
  private final ClocheService cloche;
  private final Clock horloge;

  @Autowired
  DesignationsJury(EcoleService ecoles, NotificationService notifications, ComptesJury comptes,
      ClocheService cloche) {
    this(ecoles, notifications, comptes, cloche, Clock.systemUTC());
  }

  DesignationsJury(EcoleService ecoles, NotificationService notifications, ComptesJury comptes,
      ClocheService cloche, Clock horloge) {
    this.ecoles = ecoles;
    this.notifications = notifications;
    this.comptes = comptes;
    this.cloche = cloche;
    this.horloge = horloge;
  }

  /** Date du jour dans le fuseau de l'école courante. */
  LocalDate aujourdhui() {
    return LocalDate.now(horloge.withZone(fuseau()));
  }

  /** Fuseau de l'école courante (celui par défaut sans école). */
  ZoneId fuseau() {
    return zone(ecole());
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
    cloche.notifier(membre.getUtilisateurId(), TypeNotification.JURY_DESIGNATION,
        "Désignation dans un jury", (membre.estPresident() ? "Vous présidez le jury de "
            : "Vous êtes membre du jury de ") + libelle(deliberation) + ".",
        deliberation.getId());
  }

  /** Séance ouverte : chaque membre du jury, sauf la personne qui l'a ouverte. */
  void seanceOuverte(Deliberation deliberation) {
    deliberation.getJury().forEach(m -> cloche.notifier(m.getUtilisateurId(),
        TypeNotification.SEANCE_OUVERTE, "Séance ouverte",
        "La séance du jury de " + libelle(deliberation) + " est ouverte.",
        deliberation.getId()));
  }

  /** Résultats publiés : chaque membre du jury, sauf la personne qui les a publiés. */
  void resultatsPublies(Deliberation deliberation) {
    deliberation.getJury().forEach(m -> cloche.notifier(m.getUtilisateurId(),
        TypeNotification.RESULTATS_PUBLIES, "Résultats publiés",
        "Les résultats de " + libelle(deliberation) + " sont publiés.", deliberation.getId()));
  }

  /** Réclamation enregistrée dans le délai : le président du jury. */
  void reclamationEnregistree(Reclamation r) {
    if (r.getStatut() == StatutReclamation.HORS_DELAI) {
      return;
    }
    cloche.notifier(president(r.getDeliberation()), TypeNotification.RECLAMATION_ENREGISTREE,
        "Nouvelle réclamation", r.getNumero() + " sur " + libelle(r.getDeliberation()) + " : "
            + r.getObjet(), r.getDeliberation().getId());
  }

  /**
   * Réclamation déposée par l'étudiant sur le portail (décision 0048) : les gestionnaires du
   * niveau, qui la traitent ; le président est déjà prévenu par {@link #reclamationEnregistree}.
   */
  void reclamationDeposeeParEtudiant(Reclamation r, java.util.Collection<Long> gestionnaires) {
    if (r.getStatut() == StatutReclamation.HORS_DELAI) {
      return;
    }
    Long president = president(r.getDeliberation());
    var e = r.getInscriptionAnnuelle().getEtudiant();
    for (Long gestionnaire : gestionnaires) {
      if (!gestionnaire.equals(president)) {
        cloche.notifier(gestionnaire, TypeNotification.RECLAMATION_ENREGISTREE,
            "Réclamation déposée par un étudiant", r.getNumero() + " : " + e.getNomComplet()
                + " (" + e.getMatricule() + ") sur " + libelle(r.getDeliberation()) + " : "
                + r.getObjet(), r.getDeliberation().getId());
      }
    }
  }

  /** Réouverture demandée : le président du jury, seul à pouvoir l'autoriser. */
  void reouvertureDemandee(Reclamation r) {
    cloche.notifier(president(r.getDeliberation()), TypeNotification.REOUVERTURE_DEMANDEE,
        "Réouverture à autoriser", "La réouverture de " + libelle(r.getDeliberation())
            + " est demandée pour la réclamation " + r.getNumero() + ".",
        r.getDeliberation().getId());
  }

  /** Réouverture autorisée : la personne qui l'a demandée. */
  void reouvertureAutorisee(Reclamation r) {
    cloche.notifier(r.getDemandeePar(), TypeNotification.REOUVERTURE_AUTORISEE,
        "Réouverture autorisée", libelle(r.getDeliberation()) + " est rouverte pour la "
            + "réclamation " + r.getNumero() + ".", r.getDeliberation().getId());
  }

  /** Réclamation close : la personne qui l'a enregistrée. */
  void reclamationCloturee(Reclamation r) {
    String issue = switch (r.getStatut()) {
      case ACCEPTEE -> "acceptée";
      case REJETEE -> "rejetée";
      default -> "close";
    };
    cloche.notifier(r.getEnregistreePar(), TypeNotification.RECLAMATION_CLOTUREE,
        "Réclamation " + issue, "La réclamation " + r.getNumero() + " sur "
            + libelle(r.getDeliberation()) + " est " + issue + ".", r.getDeliberation().getId());
  }

  private static Long president(Deliberation deliberation) {
    return deliberation.getJury().stream().filter(MembreJury::estPresident)
        .map(MembreJury::getUtilisateurId).findFirst().orElse(null);
  }

  private static String libelle(Deliberation deliberation) {
    return deliberation.getNiveau().getCode() + " " + deliberation.getAnnee().getCode();
  }

  private Optional<InfosEcole> ecole() {
    return ContexteEcole.ecoleCourante().flatMap(ecoles::infos);
  }

  private static ZoneId zone(Optional<InfosEcole> ecole) {
    return ZoneId.of(ecole.map(InfosEcole::fuseauHoraire).orElse(FUSEAU_PAR_DEFAUT));
  }
}
