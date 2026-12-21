package com.delibera.deliberation.domaine;

/** Cycle de vie d'une délibération (SPEC M7, section 4). */
public enum StatutDeliberation {
  EN_PREPARATION,
  PRE_DELIBEREE,
  EN_SEANCE,
  CLOTUREE,
  ROUVERTE
}
