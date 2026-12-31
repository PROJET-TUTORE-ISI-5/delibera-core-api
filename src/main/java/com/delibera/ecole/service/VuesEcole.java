package com.delibera.ecole.service;

import com.delibera.ecole.domaine.StatutEcole;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Vues des écoles pour la console de la plateforme (CU15). Des volumes seulement : ni note, ni
 * décision, ni identité d'étudiant (BNF13). Instants en UTC.
 */
public final class VuesEcole {

  /** Fuseau proposé à la création quand aucun n'est saisi (question ouverte n° 2). */
  public static final String FUSEAU_PAR_DEFAUT = "Africa/Douala";

  /**
   * Sources pas encore livrées, dont les chiffres valent 0. Vide depuis que M7 et M8 fournissent
   * leurs volumes ; le champ reste dans les réponses pour les clients existants.
   */
  public static final List<String> SOURCES_EN_ATTENTE = List.of();

  private VuesEcole() {}

  /**
   * École cliente.
   *
   * @param comptes comptes de l'école par état (colonne « Comptes » de la console)
   * @param logo un logo est déposé (décision 0034)
   */
  public record EcoleVue(Long id, String code, String nom, String sigle, StatutEcole statut,
      LocalDate dateAdhesion, String fuseauHoraire, boolean doubleAuthentification,
      Comptes comptes, boolean logo) {}

  /**
   * École à créer.
   *
   * @param fuseauHoraire nul ou vide : {@link #FUSEAU_PAR_DEFAUT}
   */
  public record NouvelleEcole(String code, String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification) {}

  /**
   * Administrateur donné à l'école par la console : lien d'activation pour une adresse libre,
   * invitation pour le compte d'une autre école (décision 0045).
   */
  public record NouvelAdministrateur(String email, String prenom, String nom) {}

  /** Comptes d'une école par état. */
  public record Comptes(long actifs, long enAttenteActivation, long desactives, long total) {}

  /**
   * Fiche d'une école.
   *
   * @param administrateur le plus ancien des administrateurs ; nul s'il n'y en a aucun
   * @param administrateurs administrateurs de l'école, du plus ancien au plus récent (0045)
   * @param historique actions {@code ECOLE_*}, de la plus récente à la plus ancienne
   */
  public record FicheEcole(EcoleVue ecole, Administrateur administrateur,
      List<Administrateur> administrateurs, Utilisation utilisation,
      List<Historique> historique) {}

  /**
   * Administrateur de l'école vu dans la fiche.
   *
   * @param statut ACTIF, EN_ATTENTE_ACTIVATION, INVITATION_ENVOYEE, VERROUILLE ou DESACTIVE
   * @param enAttente n'a pas encore rejoint l'école : il peut être remplacé et son lien renvoyé
   */
  public record Administrateur(Long id, String prenom, String nom, String email, String statut,
      Instant derniereConnexion, boolean applicationEnregistree, boolean enAttente) {}

  /**
   * Utilisation d'une école.
   *
   * @param connexions30Jours connexions réussies des 30 derniers jours
   * @param deliberationsParStatut délibérations par statut ; un statut absent vaut 0
   * @param volumeDocumentsOctets octets des PV stockés (listes et relevés sont produits à la
   *     demande)
   * @param sourcesEnAttente modules dont les chiffres ne sont pas encore disponibles
   */
  public record Utilisation(Comptes comptes, long connexions30Jours,
      Map<String, Long> deliberationsParStatut, long volumeDocumentsOctets,
      List<String> sourcesEnAttente) {}

  /** Action du journal sur l'école. */
  public record Historique(String action, Instant date, Long auteurId, String resume,
      String motif) {}

  /**
   * Tableau de bord de la console.
   *
   * @param mois mois couverts, du plus ancien au plus récent
   */
  public record UtilisationPlateforme(Map<StatutEcole, Long> ecolesParStatut,
      List<YearMonth> mois, List<UtilisationEcole> ecoles, List<String> sourcesEnAttente) {}

  /**
   * Ligne du tableau de bord.
   *
   * @param connexionsParMois connexions réussies, dans l'ordre de {@code mois}
   * @param deliberationsEnCours délibérations non clôturées
   */
  public record UtilisationEcole(Long id, String code, String nom, StatutEcole statut,
      Comptes comptes, long deliberationsEnCours, List<Long> connexionsParMois) {}
}
