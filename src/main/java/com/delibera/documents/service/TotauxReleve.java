package com.delibera.documents.service;

import com.delibera.deliberation.service.DonneesReleve;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Sous-totaux du relevé (décision 0027), agrégés à la mise en page sans recalcul des notes :
 * crédits obtenus et crédits des UE, moyenne des UE pondérée par leurs crédits (UE sans moyenne
 * exclues).
 *
 * @param moyenne nulle si aucune UE n'a de moyenne
 */
public record TotauxReleve(int creditsAcquis, int credits, BigDecimal moyenne) {

  static TotauxReleve de(List<DonneesReleve.UE> ues) {
    int acquis = 0;
    int credits = 0;
    BigDecimal somme = BigDecimal.ZERO;
    int ponderation = 0;
    for (DonneesReleve.UE ue : ues) {
      acquis += ue.creditsAcquis();
      credits += ue.credits();
      if (ue.moyenne() != null) {
        somme = somme.add(ue.moyenne().multiply(BigDecimal.valueOf(ue.credits())));
        ponderation += ue.credits();
      }
    }
    return new TotauxReleve(acquis, credits, ponderation == 0 ? null
        : somme.divide(BigDecimal.valueOf(ponderation), 2, RoundingMode.HALF_UP));
  }

  static TotauxReleve annee(List<DonneesReleve.Semestre> semestres) {
    return de(semestres.stream().flatMap(s -> s.ues().stream()).toList());
  }
}
