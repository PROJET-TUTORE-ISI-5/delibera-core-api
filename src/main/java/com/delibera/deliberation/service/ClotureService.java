package com.delibera.deliberation.service;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Validation, clôture et publication d'une délibération (CU08) ; données du PV pour M8. Les
 * droits viennent d'un rôle ou de la qualité de président du jury : la permission est vérifiée
 * dans le service (décision 0019).
 */
public interface ClotureService {

  /** Synthèse avant la validation (DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  SyntheseDeliberation synthese(Long deliberationId);

  /**
   * Valide la délibération (DELIB_VALIDER, président du jury) : refusée s'il reste un dossier à
   * délibérer sans décision ou un inscrit sans situation ; sinon CLOTUREE, acquis enregistrés
   * (origine DELIBERATION, un par étudiant et par EC).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code DOSSIERS_EN_ATTENTE},
   *     {@code TRANSITION_INTERDITE}, {@code DELIBERATION_NON_MODIFIABLE}
   */
  @PreAuthorize("isAuthenticated()")
  RapportCloture valider(Long deliberationId);

  /**
   * Publie les résultats d'une délibération clôturée (PV_GENERER, décision 0019) : ouvre le
   * délai de réclamation.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_INTERDITE}
   */
  @PreAuthorize("isAuthenticated()")
  DonneesPV publier(Long deliberationId);

  /**
   * Résultats retenus des délibérations pré-délibérées, filtrées par année et niveau, sans
   * contrôle d'accès : réservé à M8, qui vérifie STATS_CONSULTER sur chaque délibération
   * (décision 0028).
   */
  @PreAuthorize("isAuthenticated()")
  List<ResultatsDeliberation> resultats(Long anneeId, Long niveauId);

  /** Données du PV (PV_GENERER) : résultats retenus de la version en vigueur, annexes. */
  @PreAuthorize("isAuthenticated()")
  DonneesPV donneesPV(Long deliberationId);
}
