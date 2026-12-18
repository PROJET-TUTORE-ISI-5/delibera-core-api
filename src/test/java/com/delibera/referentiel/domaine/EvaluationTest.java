package com.delibera.referentiel.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.fixtures.ReferentielFictif;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Évaluation : invariant sessionCoherente (rattrapage si et seulement si RAT, même année). */
class EvaluationTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private final TypeEvaluation sn = ref.maquetteInfo.getEnseignements().get(1)
      .getTypesEvaluation().get(0);
  private final TypeEvaluation rat = ref.maquetteInfo.getEnseignements().get(1)
      .getTypesEvaluation().get(1);

  @Test
  void uneEvaluationReleveDeLaSessionDeSaNature() {
    Evaluation examen = new Evaluation(sn, ref.sessionNormale, "  Examen S1 ",
        LocalDate.of(2027, 1, 20));

    assertThat(examen.getLibelle()).isEqualTo("Examen S1");
    assertThat(Evaluation.sessionCoherente(rat, ref.sessionRattrapage)).isTrue();
    assertThatThrownBy(() -> new Evaluation(sn, ref.sessionRattrapage, "SN", null))
        .isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo(Evaluation.EVALUATION_INCOHERENTE);
    assertThatThrownBy(() -> new Evaluation(rat, ref.sessionNormale, "RAT", null))
        .isInstanceOf(RegleMetierException.class);
  }
}
