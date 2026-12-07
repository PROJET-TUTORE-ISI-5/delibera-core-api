package com.delibera.securite.web;

/** Textes communs de la documentation OpenAPI du module M1. */
final class DocumentationSecurite {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M1 – Sécurité et accès";

  static final String TAG_DESCRIPTION = "Connexion, double authentification, sessions, "
      + "activation et réinitialisation du mot de passe (CU00, CU18), « Mon compte », gestion "
      + "des utilisateurs (CU12) et des rôles (CU16). Les routes /api/v1/auth/** sont "
      + "publiques ; les autres exigent un jeton d'accès.";

  static final String PROBLEME = "application/problem+json";

  private DocumentationSecurite() {}
}
