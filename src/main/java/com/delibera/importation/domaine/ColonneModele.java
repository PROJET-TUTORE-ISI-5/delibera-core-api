package com.delibera.importation.domaine;

import java.util.List;

/**
 * Colonne du modèle d'un type de données importable (SPEC M5, section 5 ; décision 0009 :
 * modèles provisoires).
 *
 * @param nom nom de la colonne dans le modèle téléchargeable, en minuscules
 * @param description ce que contient la colonne
 * @param obligatoire une ligne sans valeur dans cette colonne est une anomalie
 * @param exemple valeur fictive, reprise dans le modèle téléchargeable
 * @param alias autres en-têtes reconnus pour proposer la correspondance (exports des écoles)
 */
public record ColonneModele(
    String nom, String description, boolean obligatoire, String exemple, List<String> alias) {

  public ColonneModele {
    alias = List.copyOf(alias);
  }

  /** Colonne qui doit être présente et remplie sur chaque ligne. */
  static ColonneModele obligatoire(String nom, String description, String exemple,
      String... alias) {
    return new ColonneModele(nom, description, true, exemple, List.of(alias));
  }

  /** Colonne qui peut manquer, ou rester vide. */
  static ColonneModele facultative(String nom, String description, String exemple,
      String... alias) {
    return new ColonneModele(nom, description, false, exemple, List.of(alias));
  }
}
