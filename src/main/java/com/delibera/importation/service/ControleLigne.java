package com.delibera.importation.service;

import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Anomalies d'une ligne, et outils de rattachement communs aux traitements. */
record ControleLigne(int ligne, List<AnomalieVue> anomalies) {

  /** Origine des dates Excel : un classeur peut livrer une date sous forme de numéro de jour. */
  private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);
  private static final Pattern NUMERO_JOUR = Pattern.compile("\\d{4,5}(\\.0+)?");
  private static final DateTimeFormatter DATE_FRANCAISE =
      DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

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

  /** AAAA-MM-JJ, JJ/MM/AAAA, ou numéro de jour d'une cellule de date Excel. */
  static Optional<LocalDate> date(String valeur) {
    String texte = valeur.strip();
    if (texte.isEmpty()) {
      return Optional.empty();
    }
    if (NUMERO_JOUR.matcher(texte).matches()) {
      return Optional.of(ORIGINE_EXCEL.plusDays(Long.parseLong(texte.split("\\.")[0])));
    }
    for (DateTimeFormatter format : List.of(DateTimeFormatter.ISO_LOCAL_DATE, DATE_FRANCAISE)) {
      try {
        return Optional.of(LocalDate.parse(texte, format));
      } catch (DateTimeParseException e) {
        // format suivant
      }
    }
    return Optional.empty();
  }
}
