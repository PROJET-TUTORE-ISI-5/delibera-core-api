package com.delibera.regles.domaine;

import java.math.BigDecimal;

/**
 * Variable d'une condition (patron Stratégie, AGENT.md section 3.4) : chaque valeur sait lire sa
 * valeur dans un {@link ContexteEvaluation}.
 */
public enum VariableRegle {
  CREDITS_ANNUELS {
    @Override
    BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId) {
      return BigDecimal.valueOf(ctx.creditsAnnuels());
    }
  },
  CREDITS_CUMULES {
    @Override
    BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId) {
      return BigDecimal.valueOf(ctx.creditsCumules());
    }
  },
  /** Crédits dus sur le niveau visé ; aucun crédit dû si le niveau n'apparaît pas. */
  DETTE_NIVEAU {
    @Override
    BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId) {
      return BigDecimal.valueOf(ctx.dettesParNiveau().getOrDefault(niveauId, 0));
    }

    @Override
    public boolean exigeNiveau() {
      return true;
    }
  },
  /** 1 si l'UE visée est validée, 0 sinon. */
  UE_VALIDEE {
    @Override
    BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId) {
      return ctx.uesValidees().contains(ueId) ? BigDecimal.ONE : BigDecimal.ZERO;
    }

    @Override
    public boolean exigeUe() {
      return true;
    }
  },
  /** Moyenne annuelle ; absente tant qu'elle n'est pas calculée. */
  MOYENNE_ANNUELLE {
    @Override
    BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId) {
      return ctx.moyenne();
    }
  };

  abstract BigDecimal lire(ContexteEvaluation ctx, Long niveauId, Long ueId);

  /** La condition désigne un niveau ({@code DETTE_NIVEAU}). */
  public boolean exigeNiveau() {
    return false;
  }

  /** La condition désigne une UE ({@code UE_VALIDEE}). */
  public boolean exigeUe() {
    return false;
  }
}
