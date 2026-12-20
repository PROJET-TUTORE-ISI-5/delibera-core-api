package com.delibera.calcul.domaine;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Relèvement d'une seule note d'EC qui suffit à satisfaire la condition dérogée (algorithme A6).
 * Le jury l'applique ou non (M7) ; rang 1 = le moins de points ajoutés.
 *
 * @param resultatEC EC visé
 * @param noteActuelle note retenue avant relèvement
 * @param noteCible note de validation, ou note éliminatoire pour seulement lever l'élimination
 * @param creditsObtenus valeur de la variable de la condition après relèvement
 */
public record OptionRelevement(ResultatEC resultatEC, BigDecimal noteActuelle,
    BigDecimal noteCible, BigDecimal pointsAjoutes, int creditsObtenus, int rang) {

  public OptionRelevement {
    Objects.requireNonNull(resultatEC, "resultatEC");
    Objects.requireNonNull(noteActuelle, "noteActuelle");
    Objects.requireNonNull(noteCible, "noteCible");
    Objects.requireNonNull(pointsAjoutes, "pointsAjoutes");
  }

  OptionRelevement avecRang(int nouveauRang) {
    return new OptionRelevement(resultatEC, noteActuelle, noteCible, pointsAjoutes,
        creditsObtenus, nouveauRang);
  }
}
