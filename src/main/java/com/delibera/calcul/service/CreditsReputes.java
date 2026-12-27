package com.delibera.calcul.service;

/**
 * Crédits réputés acquis d'un étudiant, sans acquis enregistré, ajoutés à ses crédits cumulés
 * quand le jeu de paramètres le prévoit (décisions 0040 et 0042). Jamais aux crédits annuels.
 *
 * @param niveauxAnterieurs crédits des niveaux d'avant l'année précédente, diminués des acquis
 *     enregistrés sur ces niveaux et de ce qui y manque (dettes, reprises)
 * @param anneePrecedente crédits de l'année précédente, à l'entrée d'une filière (tronc commun)
 * @param redoublement crédits des EC de son niveau auxquels un redoublant n'est pas inscrit
 */
public record CreditsReputes(int niveauxAnterieurs, int anneePrecedente, int redoublement) {

  /** Aucun crédit réputé acquis. */
  public static final CreditsReputes AUCUN = new CreditsReputes(0, 0, 0);

  public CreditsReputes {
    if (niveauxAnterieurs < 0 || anneePrecedente < 0 || redoublement < 0) {
      throw new IllegalArgumentException("Crédits réputés acquis négatifs.");
    }
  }

  public int total() {
    return niveauxAnterieurs + anneePrecedente + redoublement;
  }
}
