package com.delibera.ecole.web;

/** Textes communs de la documentation OpenAPI du module M2. */
final class DocumentationEcole {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M2 – Écoles clientes";

  static final String TAG_DESCRIPTION = "Console de la plateforme (CU15) : créer une école et son "
      + "premier administrateur, la modifier, la suspendre, la réactiver, et suivre son "
      + "utilisation (volumes seulement, BNF13). Réservé à l'administrateur de la plateforme "
      + "(ECOLE_GERER).";

  static final String PROBLEME = "application/problem+json";

  private DocumentationEcole() {}
}
