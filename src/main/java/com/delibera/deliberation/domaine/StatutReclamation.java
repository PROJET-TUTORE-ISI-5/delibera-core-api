package com.delibera.deliberation.domaine;

/** Étapes d'une réclamation (CU14). */
public enum StatutReclamation {
  /** Enregistrée dans le délai. */
  RECUE,
  /** Réouverture demandée. */
  EN_INSTRUCTION,
  /** Fondée : corrigée après réouverture, puis close. */
  ACCEPTEE,
  /** Non fondée : close. */
  REJETEE,
  /** Déposée après le délai : enregistrée puis close aussitôt. */
  HORS_DELAI;

  /** Une réclamation close ne change plus. */
  public boolean estClose() {
    return this == ACCEPTEE || this == REJETEE || this == HORS_DELAI;
  }
}
