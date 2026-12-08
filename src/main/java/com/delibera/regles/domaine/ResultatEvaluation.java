package com.delibera.regles.domaine;

import java.util.List;

/**
 * Résultat de l'évaluation d'une règle de passage (objet de valeur, SPEC section 5).
 *
 * @param echecs conditions non satisfaites, dans l'ordre de la règle ; une règle en OU peut être
 *     satisfaite avec des échecs
 */
public record ResultatEvaluation(boolean satisfaite, List<ConditionRegle> echecs) {

  public ResultatEvaluation {
    echecs = List.copyOf(echecs);
  }

  /** Échecs sur lesquels le jury ne peut pas délibérer (algorithme A5). */
  public List<ConditionRegle> echecsNonDerogeables() {
    return echecs.stream().filter(c -> !c.isDerogeable()).toList();
  }
}
