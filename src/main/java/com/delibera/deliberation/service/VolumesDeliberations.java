package com.delibera.deliberation.service;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Délibérations vues de la console de la plateforme (CU15) : des nombres par école et par statut,
 * jamais de contenu (BNF13). Appelée par M2 seulement ; aucune route ne l'expose.
 */
public interface VolumesDeliberations {

  /**
   * Délibérations de chaque école, par statut ({@code EN_PREPARATION}, {@code PRE_DELIBEREE},
   * {@code EN_SEANCE}, {@code CLOTUREE}, {@code ROUVERTE}). Une école sans délibération est absente ;
   * un statut sans délibération aussi.
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Map<Long, Map<String, Long>> parEcoleEtStatut();

  /** Délibérations non clôturées : en préparation, pré-délibérées, en séance ou rouvertes. */
  static long enCours(Map<String, Long> parStatut) {
    return parStatut.entrySet().stream()
        .filter(e -> !"CLOTUREE".equals(e.getKey()))
        .mapToLong(Map.Entry::getValue)
        .sum();
  }
}
