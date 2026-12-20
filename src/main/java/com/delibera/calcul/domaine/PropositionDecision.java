package com.delibera.calcul.domaine;

import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.VariableRegle;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Proposition de décision pour une situation (algorithme A5), avec son explication. Les options
 * de relèvement et les UE prioritaires (A6, A7) viendront au lot 3.
 */
public class PropositionDecision {

  private static final Set<VariableRegle> CREDITS =
      Set.of(VariableRegle.CREDITS_ANNUELS, VariableRegle.CREDITS_CUMULES);

  private final EtatDecision etatPropose;
  private final String explication;
  private final ReglePassage regle;
  private final List<ConditionRegle> echecs;

  public PropositionDecision(EtatDecision etatPropose, String explication, ReglePassage regle,
      List<ConditionRegle> echecs) {
    if (etatPropose == EtatDecision.SOUS_CONDITION) {
      throw new IllegalArgumentException("SOUS_CONDITION n'est jamais proposé automatiquement.");
    }
    this.etatPropose = Objects.requireNonNull(etatPropose, "etatPropose");
    this.explication = Objects.requireNonNull(explication, "explication");
    this.regle = Objects.requireNonNull(regle, "regle");
    this.echecs = List.copyOf(echecs);
  }

  /**
   * Condition de crédits dérogeable qui a échoué, pour un cas à délibérer : celle que visent les
   * options de relèvement et les UE prioritaires (A1, A6, A7).
   */
  public Optional<ConditionRegle> conditionDerogee() {
    if (etatPropose != EtatDecision.A_DELIBERER) {
      return Optional.empty();
    }
    return echecs.stream()
        .filter(c -> c.isDerogeable() && CREDITS.contains(c.getVariable()))
        .findFirst();
  }

  public EtatDecision getEtatPropose() {
    return etatPropose;
  }

  public String getExplication() {
    return explication;
  }

  public ReglePassage getRegle() {
    return regle;
  }

  /** Conditions non satisfaites, dans l'ordre de la règle. */
  public List<ConditionRegle> getEchecs() {
    return echecs;
  }
}
