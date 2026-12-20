package com.delibera.calcul.domaine;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Règle des nombres du calcul (SPEC M6, section 6) : deux décimales, {@code HALF_UP}, une seule
 * fois, à la fin de chaque note ou moyenne ; les étapes intermédiaires gardent leur précision.
 */
public final class Arrondi {

  /** Précision des quotients intermédiaires, avant l'arrondi final. */
  public static final MathContext INTERMEDIAIRE = MathContext.DECIMAL64;

  private Arrondi() {}

  public static BigDecimal final2(BigDecimal valeur) {
    return valeur.setScale(2, RoundingMode.HALF_UP);
  }

  /** Quotient sans arrondi final. */
  public static BigDecimal diviser(BigDecimal dividende, BigDecimal diviseur) {
    return dividende.divide(diviseur, INTERMEDIAIRE);
  }
}
