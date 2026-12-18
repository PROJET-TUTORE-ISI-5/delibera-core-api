package com.delibera.importation.service;

import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import java.util.List;
import java.util.Map;

/**
 * Contrôle et enregistrement des lignes d'un type de données (Stratégie, AGENT.md section 3.4).
 *
 * <p>Le socle de l'import (lecture, correspondance, aperçu, validation, rapport) est commun ;
 * chaque type de données apporte son traitement : étudiants et inscriptions, maquette,
 * inscriptions aux enseignements, notes, acquis (lots 2 à 5 de M5). Un type sans traitement
 * s'analyse, mais ne se valide pas encore ({@code TYPE_NON_DISPONIBLE}).
 */
interface TraitementImport {

  /** Type de données traité. */
  TypeDonneesImport type();

  /**
   * Contrôle la cohérence de chaque ligne (SPEC M5, section 7), sans rien modifier. Les valeurs
   * obligatoires vides sont déjà signalées par le socle.
   *
   * @return anomalies, chacune rattachée au numéro de sa ligne
   */
  List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes);

  /**
   * Enregistre les lignes retenues (sans anomalie, non exclues), avec la provenance
   * {@code importId}. Appelé dans la transaction de la validation : une erreur annule tout
   * l'import (atomicité, SPEC M5 section 8).
   *
   * @return nombre de lignes enregistrées
   */
  int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes);

  /** Ligne du fichier : numéro dans le fichier et valeurs par colonne du modèle. */
  record LigneImport(int numero, Map<String, String> valeurs) {

    public LigneImport {
      valeurs = Map.copyOf(valeurs);
    }

    /** Valeur de la colonne, chaîne vide si la colonne n'a pas de correspondance. */
    public String valeur(String colonne) {
      return valeurs.getOrDefault(colonne, "");
    }
  }
}
