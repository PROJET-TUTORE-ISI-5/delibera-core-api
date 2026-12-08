package com.delibera.referentiel.domaine;

/** Cycle de vie d'une année académique (BF01) : chaque statut ne mène qu'au suivant. */
public enum StatutAnnee {
  EN_PREPARATION,
  OUVERTE,
  CLOTUREE,
  ARCHIVEE
}
