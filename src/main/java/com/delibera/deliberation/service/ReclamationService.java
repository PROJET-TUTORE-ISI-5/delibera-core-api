package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.StatutReclamation;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Réclamations et réouverture (CU14, décision 0023). Les droits viennent d'un rôle ou de la
 * qualité de président du jury : la permission est vérifiée dans le service (décision 0019).
 */
public interface ReclamationService {

  /**
   * Recherche globale (décision 0050) : réclamations retenues, dans les délibérations de l'école
   * où l'utilisateur peut les lister (RECLAMATION_TRAITER, ou REOUVERTURE_AUTORISER), les
   * délibérations les plus récentes d'abord. Au plus {@code max}.
   */
  @PreAuthorize("isAuthenticated()")
  List<ReclamationRecherchee> rechercher(Predicate<ReclamationVue> retenue, int max);

  /** Réclamation trouvée, avec l'année et le niveau de sa délibération. */
  record ReclamationRecherchee(ReclamationVue reclamation, String anneeCode, String niveauCode) {}

  /** Réclamations d'une délibération (RECLAMATION_TRAITER, ou REOUVERTURE_AUTORISER). */
  @PreAuthorize("isAuthenticated()")
  List<ReclamationVue> lister(Long deliberationId);

  /**
   * Enregistre la réclamation d'un étudiant de la délibération (RECLAMATION_TRAITER) ; hors
   * délai, elle est close aussitôt {@code HORS_DELAI}. Journal RECLAMATION_ENREGISTREE.
   *
   * @param resultatEcId EC contesté dans la version en vigueur ; nul pour la décision
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RECLAMATION_INVALIDE}
   */
  @PreAuthorize("isAuthenticated()")
  ReclamationVue enregistrer(Long deliberationId, Long inscriptionAnnuelleId, Long resultatEcId,
      String objet, String motif);

  /**
   * Réclamation déposée par l'étudiant sur le portail (décision 0048), pendant le délai qui suit
   * la publication : même circuit qu'au guichet, sans auteur parmi le personnel. Le portail a
   * vérifié que la situation est celle de l'étudiant connecté. Le président du jury et les
   * gestionnaires du niveau (RECLAMATION_TRAITER) sont prévenus. Journal RECLAMATION_ENREGISTREE.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RECLAMATION_INVALIDE},
   *     {@code RECLAMATION_HORS_DELAI}
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  ReclamationVue deposerParEtudiant(Long deliberationId, Long inscriptionAnnuelleId,
      Long resultatEcId, String objet, String motif);

  /** Réclamations d'un étudiant, les plus récentes d'abord (portail, décision 0048). */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  List<ReclamationVue> deLEtudiant(Long etudiantId);

  /**
   * Le gestionnaire demande la réouverture (RECLAMATION_TRAITER) : la réclamation passe
   * {@code EN_INSTRUCTION}. Journal REOUVERTURE_DEMANDEE.
   */
  @PreAuthorize("isAuthenticated()")
  ReclamationVue demanderReouverture(Long reclamationId, String motif);

  /**
   * Le président autorise la réouverture demandée (REOUVERTURE_AUTORISER) : la délibération
   * passe {@code ROUVERTE}. Journal REOUVERTURE.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RECLAMATION_INVALIDE},
   *     {@code TRANSITION_INTERDITE}
   */
  @PreAuthorize("isAuthenticated()")
  ReclamationVue rouvrir(Long deliberationId, Long reclamationId, String motif);

  /**
   * Clôt la réclamation (RECLAMATION_TRAITER) : {@code ACCEPTEE} après la correction et la
   * nouvelle clôture, {@code REJETEE} si elle n'est pas fondée. Journal RECLAMATION_CLOTUREE.
   */
  @PreAuthorize("isAuthenticated()")
  ReclamationVue cloturer(Long reclamationId, StatutReclamation statut, String issue);
}
