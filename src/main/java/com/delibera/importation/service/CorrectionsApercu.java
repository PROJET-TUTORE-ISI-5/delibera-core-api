package com.delibera.importation.service;

import com.delibera.importation.domaine.CorrectionImport;
import com.delibera.importation.service.LectureFichier.LigneLue;
import com.delibera.importation.service.LectureFichier.Tableau;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Applique les corrections de l'aperçu au tableau lu dans le fichier (décision 0049). */
final class CorrectionsApercu {

  private CorrectionsApercu() {}

  /** Tableau du fichier, cellules corrigées remplacées. */
  static Tableau appliquer(Tableau tableau, List<CorrectionImport> corrections) {
    if (corrections.isEmpty()) {
      return tableau;
    }
    Map<Integer, Map<Integer, String>> parLigne = parLigne(corrections);
    List<LigneLue> lignes = new ArrayList<>(tableau.lignes().size());
    for (LigneLue ligne : tableau.lignes()) {
      Map<Integer, String> cellules = parLigne.get(ligne.numero());
      if (cellules == null) {
        lignes.add(ligne);
        continue;
      }
      List<String> valeurs = new ArrayList<>(ligne.valeurs());
      cellules.forEach((colonne, valeur) -> {
        while (valeurs.size() <= colonne) {
          valeurs.add("");
        }
        valeurs.set(colonne, valeur);
      });
      lignes.add(new LigneLue(ligne.numero(), valeurs));
    }
    return new Tableau(tableau.entetes(), lignes);
  }

  /** Corrections par numéro de ligne, puis par position de colonne. */
  static Map<Integer, Map<Integer, String>> parLigne(List<CorrectionImport> corrections) {
    Map<Integer, Map<Integer, String>> parLigne = new HashMap<>();
    for (CorrectionImport c : corrections) {
      parLigne.computeIfAbsent(c.getLigne(), l -> new HashMap<>())
          .put(c.getColonne(), c.getValeur());
    }
    return parLigne;
  }

  /** Valeur d'une cellule du fichier ; vide au-delà des valeurs lues. */
  static String valeur(LigneLue ligne, int colonne) {
    return colonne < ligne.valeurs().size() ? ligne.valeurs().get(colonne) : "";
  }
}
