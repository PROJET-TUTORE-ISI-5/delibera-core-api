package com.delibera.importation.service;

/**
 * Codes des anomalies de ligne, communs aux traitements des types de données. Une anomalie
 * n'est pas une erreur HTTP : elle écarte sa ligne de l'enregistrement et figure dans l'aperçu
 * et le rapport.
 */
final class CodesAnomalie {

  // Rattachement au référentiel
  static final String NIVEAU_INCONNU = "NIVEAU_INCONNU";
  static final String FILIERE_INCONNUE = "FILIERE_INCONNUE";
  static final String SPECIALITE_INCONNUE = "SPECIALITE_INCONNUE";
  static final String CLASSE_INCONNUE = "CLASSE_INCONNUE";
  static final String SEMESTRE_INCONNU = "SEMESTRE_INCONNU";
  static final String EC_INCONNU = "EC_INCONNU";
  static final String ANNEE_INCONNUE = "ANNEE_INCONNUE";
  static final String ANNEE_POSTERIEURE = "ANNEE_POSTERIEURE";
  static final String ANNEE_NON_ANTERIEURE = "ANNEE_NON_ANTERIEURE";
  static final String ORIGINE_ACQUIS_INVALIDE = "ORIGINE_ACQUIS_INVALIDE";
  static final String CREDITS_INVALIDES = "CREDITS_INVALIDES";
  static final String ACQUIS_EXISTANT = "ACQUIS_EXISTANT";
  static final String SESSION_ABSENTE = "SESSION_ABSENTE";

  // Valeurs
  static final String STATUT_INSCRIPTION_INCONNU = "STATUT_INSCRIPTION_INCONNU";
  static final String MOTIF_INCONNU = "MOTIF_INCONNU";
  static final String TYPE_EVALUATION_INCONNU = "TYPE_EVALUATION_INCONNU";
  static final String STATUT_NOTE_INCONNU = "STATUT_NOTE_INCONNU";
  static final String RAT_HORS_RATTRAPAGE = "RAT_HORS_RATTRAPAGE";
  static final String DATE_INVALIDE = "DATE_INVALIDE";
  static final String DATE_EVALUATION_INCOHERENTE = "DATE_EVALUATION_INCOHERENTE";
  static final String NOMBRE_INVALIDE = "NOMBRE_INVALIDE";
  static final String OUI_NON_INVALIDE = "OUI_NON_INVALIDE";
  static final String VALEUR_TROP_LONGUE = "VALEUR_TROP_LONGUE";

  // Fichier et données existantes
  static final String DOUBLON_FICHIER = "DOUBLON_FICHIER";
  static final String ETUDIANT_DIFFERENT = "ETUDIANT_DIFFERENT";
  static final String INSCRIPTION_EXISTANTE = "INSCRIPTION_EXISTANTE";
  static final String ETUDIANT_NON_INSCRIT = "ETUDIANT_NON_INSCRIT";
  static final String ENSEIGNEMENT_INTROUVABLE = "ENSEIGNEMENT_INTROUVABLE";
  static final String ENSEIGNEMENT_AMBIGU = "ENSEIGNEMENT_AMBIGU";
  static final String DETTE_INCONNUE = "DETTE_INCONNUE";
  static final String NON_INSCRIT_ENSEIGNEMENT = "NON_INSCRIT_ENSEIGNEMENT";
  static final String TYPE_EVALUATION_ABSENT = "TYPE_EVALUATION_ABSENT";
  static final String TYPE_EVALUATION_AMBIGU = "TYPE_EVALUATION_AMBIGU";
  static final String INSCRIPTION_PEDAGOGIQUE_EXISTANTE = "INSCRIPTION_PEDAGOGIQUE_EXISTANTE";
  static final String MAQUETTE_EXISTANTE = "MAQUETTE_EXISTANTE";
  static final String CREDITS_INCOHERENTS = "CREDITS_INCOHERENTS";
  static final String EVALUATION_INCOHERENTE = "EVALUATION_INCOHERENTE";
  static final String OBLIGATOIRE_INCOHERENT = "OBLIGATOIRE_INCOHERENT";
  static final String UE_INCOMPLETE = "UE_INCOMPLETE";

  // Accès
  static final String HORS_PERIMETRE = "HORS_PERIMETRE";

  private CodesAnomalie() {}
}
