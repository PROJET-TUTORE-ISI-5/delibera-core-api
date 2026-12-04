package com.delibera.securite.domaine;

/** Portée d'une affectation de rôle (SPEC M1, section 5). */
public enum TypePerimetre {
  /** Toute l'école ; {@code perimetreId} est nul. */
  ECOLE,
  /** Un cycle (M3) ; {@code perimetreId} est l'identifiant du cycle. */
  CYCLE,
  /** Un niveau (M3) ; {@code perimetreId} est l'identifiant du niveau. */
  NIVEAU
}
