package com.delibera.regles.domaine;

import java.math.BigDecimal;

/**
 * Opérateur d'une condition (patron Stratégie, AGENT.md section 3.4) : chaque valeur sait comparer
 * une valeur observée à la valeur attendue, et dire si un seuil limite reste en deçà de la valeur.
 */
public enum OperateurComparaison {
  SUP_EGAL(">=") {
    @Override
    boolean comparer(int ordre) {
      return ordre >= 0;
    }

    @Override
    public boolean seuilLimiteCoherent(BigDecimal valeur, BigDecimal seuil) {
      return seuil.compareTo(valeur) < 0;
    }
  },
  SUP(">") {
    @Override
    boolean comparer(int ordre) {
      return ordre > 0;
    }

    @Override
    public boolean seuilLimiteCoherent(BigDecimal valeur, BigDecimal seuil) {
      return seuil.compareTo(valeur) < 0;
    }
  },
  INF_EGAL("<=") {
    @Override
    boolean comparer(int ordre) {
      return ordre <= 0;
    }

    @Override
    public boolean seuilLimiteCoherent(BigDecimal valeur, BigDecimal seuil) {
      return seuil.compareTo(valeur) > 0;
    }
  },
  INF("<") {
    @Override
    boolean comparer(int ordre) {
      return ordre < 0;
    }

    @Override
    public boolean seuilLimiteCoherent(BigDecimal valeur, BigDecimal seuil) {
      return seuil.compareTo(valeur) > 0;
    }
  },
  EGAL("=") {
    @Override
    boolean comparer(int ordre) {
      return ordre == 0;
    }
  },
  DIFFERENT("!=") {
    @Override
    boolean comparer(int ordre) {
      return ordre != 0;
    }
  };

  private final String symbole;

  OperateurComparaison(String symbole) {
    this.symbole = symbole;
  }

  /** Symbole lisible, pour les messages. */
  public String getSymbole() {
    return symbole;
  }

  /** Applique l'opérateur au signe de {@code observee.compareTo(attendue)}. */
  abstract boolean comparer(int ordre);

  /**
   * {@code observee <opérateur> attendue}. Une valeur observée absente (moyenne non calculée)
   * ne satisfait aucune condition.
   */
  public boolean evaluer(BigDecimal observee, BigDecimal attendue) {
    return observee != null && comparer(observee.compareTo(attendue));
  }

  /** {@code observee <sens> seuil}, pour la marge d'une condition {@code =} (décision 0043). */
  static boolean evaluerVers(BigDecimal observee, BigDecimal seuil, OperateurComparaison sens) {
    return sens.evaluer(observee, seuil);
  }

  /**
   * Le seuil limite n'atteint pas la valeur de la condition (CU02) : strictement inférieur pour
   * {@code >=} et {@code >}, strictement supérieur pour {@code <=} et {@code <} (SPEC, section 7,
   * validé le 08/12/2026), différent pour {@code =} et {@code !=}.
   */
  public boolean seuilLimiteCoherent(BigDecimal valeur, BigDecimal seuil) {
    return seuil.compareTo(valeur) != 0;
  }
}
