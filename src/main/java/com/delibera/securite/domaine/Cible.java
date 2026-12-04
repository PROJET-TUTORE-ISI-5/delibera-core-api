package com.delibera.securite.domaine;

/**
 * Objet visé par une requête, pour le contrôle d'accès A8 (SPEC M1, section 8). Chaque champ est
 * facultatif : une cible de niveau porte aussi son cycle, pour qu'une affectation sur le cycle la
 * couvre.
 */
public record Cible(Long ecoleId, Long cycleId, Long niveauId, Long deliberationId) {

  /** Cible qui vise l'école entière. */
  public static Cible ecole(Long ecoleId) {
    return new Cible(ecoleId, null, null, null);
  }

  /** Cible qui vise un cycle. */
  public static Cible cycle(Long ecoleId, Long cycleId) {
    return new Cible(ecoleId, cycleId, null, null);
  }

  /** Cible qui vise un niveau de son cycle. */
  public static Cible niveau(Long ecoleId, Long cycleId, Long niveauId) {
    return new Cible(ecoleId, cycleId, niveauId, null);
  }

  /** Cible qui vise une délibération d'un niveau. */
  public static Cible deliberation(Long ecoleId, Long cycleId, Long niveauId,
      Long deliberationId) {
    return new Cible(ecoleId, cycleId, niveauId, deliberationId);
  }
}
