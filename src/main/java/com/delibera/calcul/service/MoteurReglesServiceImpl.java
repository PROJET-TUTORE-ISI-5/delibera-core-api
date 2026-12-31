package com.delibera.calcul.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ContexteEvaluation;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ResultatEvaluation;
import com.delibera.regles.domaine.VariableRegle;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Implémentation de {@link MoteurReglesService}. Sans état ni dépôt. */
@Service
class MoteurReglesServiceImpl implements MoteurReglesService {

  private static final Set<VariableRegle> CREDITS =
      Set.of(VariableRegle.CREDITS_ANNUELS, VariableRegle.CREDITS_CUMULES);

  private final CalculService calcul;

  MoteurReglesServiceImpl(CalculService calcul) {
    this.calcul = calcul;
  }

  @Override
  public PropositionDecision proposer(SituationAcademique s, ReglePassage r,
      DossierEtudiant dossier, Reglages p) {
    ContexteEvaluation ctx = s.versContexte();
    ResultatEvaluation res = r.evaluer(ctx);
    String regle = "règle " + r.getCode() + " version " + r.getVersion();
    if (s.estIncomplete()) {
      // Des notes manquent : aucune décision automatique, le jury examine le dossier (0015)
      return new PropositionDecision(EtatDecision.A_DELIBERER,
          "dossier incomplet : notes manquantes ; " + regle, r, res.echecs());
    }
    if (res.satisfaite()) {
      // Second calcul sans les notes de rattrapage, en mémoire et non enregistré
      SituationAcademique sansRattrapage = calcul.calculerSituation(dossier, p, false);
      boolean sansRat = r.evaluer(sansRattrapage.versContexte()).satisfaite();
      return new PropositionDecision(sansRat ? EtatDecision.ADMIS
          : EtatDecision.ADMIS_APRES_RATTRAPAGE,
          (sansRat ? "conditions satisfaites" : "conditions satisfaites grâce au rattrapage")
              + " ; " + regle, r, res.echecs());
    }
    return new PropositionDecision(etatEchec(res, ctx), explication(res.echecs(), ctx, regle),
        r, res.echecs());
  }

  @Override
  public EtatDecision simuler(SituationAcademique s, OperateurLogique combinaison,
      List<ConditionRegle> conditions) {
    if (s.estIncomplete()) {
      return EtatDecision.A_DELIBERER;
    }
    ContexteEvaluation ctx = s.versContexte();
    ResultatEvaluation res = evaluer(combinaison, conditions, ctx);
    if (!res.satisfaite()) {
      return etatEchec(res, ctx);
    }
    return s.versContexteSessionNormale()
        .map(sn -> evaluer(combinaison, conditions, sn).satisfaite() ? EtatDecision.ADMIS
            : EtatDecision.ADMIS_APRES_RATTRAPAGE)
        .orElse(s.getProposition() != null
            && s.getProposition().getEtatPropose() == EtatDecision.ADMIS_APRES_RATTRAPAGE
            ? EtatDecision.ADMIS_APRES_RATTRAPAGE : EtatDecision.ADMIS);
  }

  private static ResultatEvaluation evaluer(OperateurLogique combinaison,
      List<ConditionRegle> conditions, ContexteEvaluation ctx) {
    List<ConditionRegle> echecs = conditions.stream().filter(c -> !c.estSatisfaite(ctx))
        .toList();
    return new ResultatEvaluation(
        combinaison.combiner(conditions.size(), conditions.size() - echecs.size()), echecs);
  }

  /** État d'une règle non satisfaite (A5) : bloqué, ajourné, ou à délibérer dans la marge. */
  private static EtatDecision etatEchec(ResultatEvaluation res, ContexteEvaluation ctx) {
    Optional<ConditionRegle> bloquante = res.echecsNonDerogeables().stream().findFirst();
    if (bloquante.isPresent()) {
      return bloquante.get().getVariable() == VariableRegle.DETTE_NIVEAU
          ? EtatDecision.BLOQUE_POUR_DETTE : EtatDecision.AJOURNE;
    }
    for (ConditionRegle c : res.echecs()) {
      if (CREDITS.contains(c.getVariable())
          && (c.getSeuilLimite() == null || !c.atteintSeuilLimite(ctx))) {
        // Sans seuil limite, ou en dessous : pas de marge pour le jury (T02)
        return EtatDecision.AJOURNE;
      }
    }
    // Entre le seuil limite et le seuil (T03, T06)
    return EtatDecision.A_DELIBERER;
  }

  /** Par exemple : « crédits annuels 42 < 45 ; seuil limite 42 ; règle ING-N1 version 1 ». */
  private static String explication(List<ConditionRegle> echecs, ContexteEvaluation ctx,
      String regle) {
    List<String> parties = new ArrayList<>();
    for (ConditionRegle c : echecs) {
      parties.add(libelle(c) + " " + nombre(c.valeurObservee(ctx)) + " "
          + contraire(c.getOperateur().getSymbole()) + " " + nombre(c.getValeur()));
      if (c.getSeuilLimite() != null) {
        parties.add("seuil limite " + nombre(c.getSeuilLimite()));
      }
      if (!c.isDerogeable()) {
        parties.add("condition non dérogeable");
      }
    }
    parties.add(regle);
    return String.join(" ; ", parties);
  }

  private static String libelle(ConditionRegle c) {
    return switch (c.getVariable()) {
      case CREDITS_ANNUELS -> "crédits annuels";
      case CREDITS_CUMULES -> "crédits cumulés";
      case DETTE_NIVEAU -> "dette du niveau " + c.getNiveau().getCode();
      case UE_VALIDEE -> "UE " + c.getUe().getCodeUE() + " validée";
      case MOYENNE_ANNUELLE -> "moyenne annuelle";
    };
  }

  /** Symbole de la condition non satisfaite : {@code >=} devient {@code <}. */
  private static String contraire(String symbole) {
    return switch (symbole) {
      case ">=" -> "<";
      case ">" -> "<=";
      case "<=" -> ">";
      case "<" -> ">=";
      case "=" -> "!=";
      default -> "=";
    };
  }

  private static String nombre(BigDecimal valeur) {
    return valeur == null ? "non calculée" : valeur.stripTrailingZeros().toPlainString();
  }
}
