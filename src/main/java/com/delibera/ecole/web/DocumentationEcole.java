package com.delibera.ecole.web;

/** Textes communs de la documentation OpenAPI du module M2. */
final class DocumentationEcole {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M2 – Écoles clientes";

  static final String TAG_DESCRIPTION = "Console de la plateforme (CU15, ECOLE_GERER) : créer une "
      + "école et son premier administrateur, la modifier, la suspendre, la réactiver, et "
      + "suivre son utilisation (volumes seulement, BNF13). Et pour les comptes d'école : lire "
      + "son école et la paramétrer (/api/v1/ecoles/courante, PARAM_GERER).";

  static final String PROBLEME = "application/problem+json";

  private DocumentationEcole() {}
}
