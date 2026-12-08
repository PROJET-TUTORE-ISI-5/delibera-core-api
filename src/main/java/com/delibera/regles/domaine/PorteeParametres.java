package com.delibera.regles.domaine;

/**
 * Portée d'un jeu de paramètres : toute l'école, un cycle ou un niveau. Le plus précis s'applique
 * (algorithme A2).
 */
public enum PorteeParametres {
  ECOLE(1),
  CYCLE(2),
  NIVEAU(3);

  private final int precision;

  PorteeParametres(int precision) {
    this.precision = precision;
  }

  /** Plus la valeur est grande, plus la portée est précise. */
  public int getPrecision() {
    return precision;
  }
}
