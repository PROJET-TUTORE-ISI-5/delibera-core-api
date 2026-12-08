package com.delibera.referentiel.domaine;

/**
 * Nature d'un type d'évaluation : contrôle continu, travaux pratiques, session normale ou
 * rattrapage. Toujours prise dans cette énumération, jamais déduite du libellé.
 */
public enum NatureEvaluation {
  CC,
  TP,
  SN,
  RAT
}
