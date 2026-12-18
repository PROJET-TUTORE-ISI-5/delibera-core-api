package com.delibera.importation.domaine;

/** Étape d'un import : aperçu en attente de validation, puis validé (décision 0009). */
public enum StatutImport {
  /** Aperçu produit, contenu gardé 24 heures au plus. */
  EN_ATTENTE,
  /** Lignes retenues enregistrées ; le contenu du fichier est effacé. */
  VALIDE
}
