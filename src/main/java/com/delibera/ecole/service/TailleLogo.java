package com.delibera.ecole.service;

/**
 * Dimensions intrinsèques d'un logo (décision 0052) : pixels d'un PNG, unités de la
 * {@code viewBox} d'un SVG. Seules les proportions comptent pour l'affichage.
 */
public record TailleLogo(double largeur, double hauteur) {

  /** Taille qui tient dans {@code largeurMax} × {@code hauteurMax}, proportions gardées. */
  public TailleLogo dans(double largeurMax, double hauteurMax) {
    double echelle = Math.min(largeurMax / largeur, hauteurMax / hauteur);
    return new TailleLogo(largeur * echelle, hauteur * echelle);
  }
}
