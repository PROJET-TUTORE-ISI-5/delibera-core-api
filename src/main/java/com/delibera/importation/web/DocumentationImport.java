package com.delibera.importation.web;

/** Textes communs de la documentation OpenAPI du module M5. */
final class DocumentationImport {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M5 – Import";

  static final String TAG_DESCRIPTION = "Import des données par fichiers Excel (.xlsx) ou CSV "
      + "(UTF-8), seule porte d'entrée des données (BNF11) : modèles téléchargeables, aperçu "
      + "avec correspondance des colonnes et anomalies, puis validation atomique (CU03, CU07). "
      + "Une note n'est jamais écrasée (BNF04). Permission : DONNEES_IMPORTER, ou "
      + "RATTRAPAGE_SAISIR pour les notes de rattrapage. Consultation des étudiants et des "
      + "inscriptions annuelles importés : DOSSIER_CONSULTER.";

  static final String PROBLEME = "application/problem+json";

  private DocumentationImport() {}
}
