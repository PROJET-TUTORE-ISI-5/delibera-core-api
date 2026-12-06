package com.delibera.referentiel.service;

import java.util.Optional;

/**
 * Lecture du référentiel par les autres modules (interface {@code IReferentiel} du cahier de
 * conception).
 *
 * <p>Seules les méthodes utiles à M1 sont livrées pour l'instant (décision 0002). Elles renvoient
 * des {@code record}, jamais des entités, et ne connaissent pas les types de M1 : M3 ne dépend pas
 * de M1. Elles ne sont exposées par aucune route, d'où l'absence de {@code @PreAuthorize}.
 */
public interface ReferentielService {

  /**
   * Cycle de l'école courante.
   *
   * @return vide si le cycle n'existe pas ou appartient à une autre école (filtre d'isolation)
   */
  Optional<CycleResume> cycle(Long cycleId);

  /**
   * Niveau de l'école courante, avec son cycle.
   *
   * @return vide si le niveau n'existe pas ou appartient à une autre école (filtre d'isolation)
   */
  Optional<NiveauResume> niveau(Long niveauId);
}
