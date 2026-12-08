package com.delibera.regles.domaine;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Valeurs d'un étudiant auxquelles s'applique une règle de passage (objet de valeur, SPEC section
 * 5). Construit par M6 ; jamais enregistré.
 *
 * @param dettesParNiveau crédits dus, par identifiant de niveau
 * @param moyenne moyenne annuelle, ou {@code null} si elle n'est pas calculée
 * @param uesValidees identifiants des UE validées
 */
public record ContexteEvaluation(int creditsAnnuels, int creditsCumules,
    Map<Long, Integer> dettesParNiveau, BigDecimal moyenne, Set<Long> uesValidees) {

  public ContexteEvaluation {
    dettesParNiveau = dettesParNiveau == null ? Map.of() : Map.copyOf(dettesParNiveau);
    uesValidees = uesValidees == null ? Set.of() : Set.copyOf(uesValidees);
  }

  /** Valeur de la variable pour cet étudiant ; niveau ou UE visés selon la variable. */
  public BigDecimal valeurDe(VariableRegle variable, Long niveauId, Long ueId) {
    return variable.lire(this, niveauId, ueId);
  }
}
