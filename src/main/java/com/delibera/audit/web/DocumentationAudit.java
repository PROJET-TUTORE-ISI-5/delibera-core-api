package com.delibera.audit.web;

/** Textes communs de la documentation OpenAPI du module M9. */
final class DocumentationAudit {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M9 – Audit";

  static final String TAG_DESCRIPTION = "Consultation du journal d'audit de l'école (CU11), en "
      + "lecture seule : modifications, connexions et refus d'accès, avec leurs valeurs avant et "
      + "après. Aucune entrée ne se modifie ni ne se supprime (BNF03). Permission : "
      + "AUDIT_CONSULTER.";

  static final String PROBLEME = "application/problem+json";

  static final String XLSX =
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

  private DocumentationAudit() {}
}
