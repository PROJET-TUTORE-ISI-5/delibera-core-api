package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.StatutReclamation;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Réclamations et réouverture (CU14, décision 0023). Les droits viennent d'un rôle ou de la
 * qualité de président du jury : la permission est vérifiée dans le service (décision 0019).
 */
public interface ReclamationService {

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
