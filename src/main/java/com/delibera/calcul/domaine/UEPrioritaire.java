package com.delibera.calcul.domaine;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * UE d'une composition minimale qui comblerait le manque de crédits (algorithme A7), pour une
 * décision {@code SOUS_CONDITION} du jury. Rang 1 = l'UE la plus proche de la validation.
 *
 * @param creditsApportes crédits de l'UE encore non acquis
 * @param ecart note de validation moins la moyenne de l'UE (zéro si elle l'atteint déjà)
 */
public record UEPrioritaire(ResultatUE resultatUE, int creditsApportes, BigDecimal ecart,
    int rang) {

  public UEPrioritaire {
    Objects.requireNonNull(resultatUE, "resultatUE");
    Objects.requireNonNull(ecart, "ecart");
  }
}
