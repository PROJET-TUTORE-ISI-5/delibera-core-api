package com.delibera.importation.service;

import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Anomalies d'une ligne, et outils de rattachement communs aux traitements. */
record ControleLigne(int ligne, List<AnomalieVue> anomalies) {

  void anomalie(String colonne, String code, String message) {
    anomalies.add(new AnomalieVue(ligne, colonne, code, message));
  }

  void longueur(String colonne, String valeur, int maximum) {
    if (valeur.length() > maximum) {
      anomalie(colonne, CodesAnomalie.VALEUR_TROP_LONGUE, "Valeur trop longue pour " + colonne
          + " : " + maximum + " caractères au plus.");
    }
  }

  /** Objet désigné par la colonne ; nul et signalé s'il est inconnu, nul si la case est vide. */
  <T> T reference(String colonne, LigneImport ligneImport, Map<String, T> objets, String code,
      String message) {
    String valeur = ligneImport.valeur(colonne);
    if (valeur.isEmpty()) {
      return null;
    }
    T objet = objets.get(cle(valeur));
    if (objet == null) {
      anomalie(colonne, code, message + valeur + ".");
    }
    return objet;
  }

  /** Codes et libellés sont rapprochés sans tenir compte de la casse ni des espaces autour. */
  static String cle(String valeur) {
    return valeur.strip().toUpperCase(Locale.ROOT);
  }

  /** Index par clé ({@link #cle}) ; en cas de doublon de clé, le premier objet est gardé. */
  static <T> Map<String, T> parCle(Collection<T> objets, Function<T, String> cle) {
    Map<String, T> parCle = new HashMap<>();
    objets.forEach(o -> parCle.putIfAbsent(cle(cle.apply(o)), o));
    return parCle;
  }

  /** Objet de l'index pour une valeur, nul si la valeur est vide ou inconnue. */
  static <T> T trouver(Map<String, T> objets, String valeur) {
    return valeur.isEmpty() ? null : objets.get(cle(valeur));
  }
}
