package com.delibera.regles.web;

/** Textes communs de la documentation OpenAPI du module M4. */
final class DocumentationRegles {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M4 – Règles et paramètres";

  static final String TAG_DESCRIPTION = "Règles de passage d'un niveau au suivant (CU02) et jeux "
      + "de paramètres de délibération (CU13) : brouillons, versions, activation. Aucune valeur "
      + "n'est écrite dans le code (BNF02). Règles : REGLE_GERER (lecture aussi avec "
      + "DOSSIER_CONSULTER) ; paramètres : PARAM_GERER.";

  static final String PROBLEME = "application/problem+json";

  private DocumentationRegles() {}
}
