package com.delibera.calcul.domaine;

/**
 * État proposé par le calcul ou retenu par le jury. {@code SOUS_CONDITION} n'est jamais proposé
 * automatiquement : seul le jury le décide (M7).
 */
public enum EtatDecision {
  ADMIS,
  A_DELIBERER,
  AJOURNE,
  BLOQUE_POUR_DETTE,
  ADMIS_APRES_RATTRAPAGE,
  SOUS_CONDITION
}
