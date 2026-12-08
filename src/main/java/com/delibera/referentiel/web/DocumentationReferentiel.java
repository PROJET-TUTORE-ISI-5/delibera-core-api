package com.delibera.referentiel.web;

/** Textes communs de la documentation OpenAPI du module M3. */
final class DocumentationReferentiel {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M3 – Référentiel et maquettes";

  static final String TAG_DESCRIPTION = "Organisation académique de l'école (CU01) : années "
      + "académiques, semestres et sessions d'évaluation, cycles et niveaux, filières et "
      + "spécialités, classes, catalogue des UE et des EC, maquette de chaque année. Lecture : "
      + "tout utilisateur de l'école ; écriture : REFERENTIEL_GERER.";

  static final String PROBLEME = "application/problem+json";

  private DocumentationReferentiel() {}
}
