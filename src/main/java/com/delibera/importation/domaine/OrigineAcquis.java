package com.delibera.importation.domaine;

/**
 * Provenance d'un acquis : clôture d'une délibération (M7), import d'un acquis d'une année
 * antérieure, ou équivalence accordée.
 */
public enum OrigineAcquis {
  DELIBERATION,
  IMPORT_HISTORIQUE,
  EQUIVALENCE
}
