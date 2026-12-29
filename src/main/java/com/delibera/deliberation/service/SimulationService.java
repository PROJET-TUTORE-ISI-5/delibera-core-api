package com.delibera.deliberation.service;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/** Simulation des seuils de la règle de passage pendant la séance (décision 0047). */
public interface SimulationService {

  /**
   * Réévalue les propositions des situations en vigueur avec ces seuils, sans recalcul des notes
   * ni enregistrement. DOSSIER_CONSULTER (le jury l'a par ses droits de jury), séance ouverte ou
   * délibération rouverte.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_INTERDITE} hors
   *     séance, {@code CONDITION_INCONNUE}, {@code SEUIL_LIMITE_INVALIDE},
   *     {@code SEUIL_LIMITE_SANS_DEROGATION}
   */
  @PreAuthorize("isAuthenticated()")
  SimulationDeliberation simuler(Long deliberationId, List<SimulationDeliberation.Seuil> seuils);
}
