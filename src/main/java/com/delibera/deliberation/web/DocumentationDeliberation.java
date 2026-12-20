package com.delibera.deliberation.web;

/** Textes communs de la documentation OpenAPI du module M7. */
final class DocumentationDeliberation {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M7 – Délibération";

  static final String TAG_DESCRIPTION = "Délibération d'une année et d'un niveau : création, "
      + "pré-délibération (calcul de chaque situation par M6, versions figées des paramètres et "
      + "des règles), consultation des situations et des propositions (CU04). La plateforme "
      + "propose, le jury décide. Création et lancement : PREDELIB_LANCER sur le niveau ; "
      + "jury : JURY_CONSTITUER ; consultation : DOSSIER_CONSULTER sur le niveau, ou membre du "
      + "jury de la délibération (A8) ; séance : président du jury ou PREDELIB_LANCER.";

  static final String PROBLEME = "application/problem+json";

  private DocumentationDeliberation() {}
}
