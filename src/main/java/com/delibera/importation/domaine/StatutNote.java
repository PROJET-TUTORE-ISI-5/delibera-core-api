package com.delibera.importation.domaine;

/** Statut d'une note (SPEC M5, section 6). Seul {@code PRESENT} porte une valeur. */
public enum StatutNote {
  PRESENT,
  ABSENT,
  ABSENT_JUSTIFIE,
  FRAUDE,
  DISPENSE
}
