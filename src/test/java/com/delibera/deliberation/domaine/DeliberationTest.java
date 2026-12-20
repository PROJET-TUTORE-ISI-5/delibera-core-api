package com.delibera.deliberation.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeliberationTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2027, 2, 1, 9, 0);

  private final AnneeAcademique annee = new AnneeAcademique("2026-2027",
      LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31));
  private final Niveau ing1 = new Niveau("ING1", 1, "Ingénieur 1", false,
      new Cycle("ING", "Cycle ingénieur"));
  private final ParametreDeliberation parametres = new ParametreDeliberation(annee,
      PorteeParametres.ECOLE, null, null, new Reglages(60, new BigDecimal("10"),
          new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN,
          ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15,
          3));

  @Test
  void uneNouvelleDeliberationEstEnPreparationEtNonFigee() {
    Deliberation d = new Deliberation(annee, ing1);

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.EN_PREPARATION);
    assertThat(d.estModifiable()).isTrue();
    assertThat(d.estFigee()).isFalse();
    assertThat(d.regleApplicable(null, null)).isEmpty();
  }

  @Test
  void lesVersionsNeSontFigeesQuAuPremierLancement() {
    Deliberation d = new Deliberation(annee, ing1);
    ReglePassage v1 = regle("ING1-PASSAGE");

    assertThat(d.figer(parametres, List.of(v1))).isTrue();
    d.marquerPreDeliberee(MAINTENANT);
    assertThat(d.figer(parametres, List.of(regle("AUTRE")))).isFalse();

    assertThat(d.getStatut()).isEqualTo(StatutDeliberation.PRE_DELIBEREE);
    assertThat(d.getDatePreDeliberation()).isEqualTo(MAINTENANT);
    assertThat(d.getRegles()).containsExactly(v1);
    assertThat(d.regleApplicable(null, null)).contains(v1);
  }

  @Test
  void laPreDeliberationNeSeRelancePlusApresLOuvertureDeLaSeance() throws Exception {
    Deliberation enSeance = avecStatut(StatutDeliberation.EN_SEANCE);
    Deliberation cloturee = avecStatut(StatutDeliberation.CLOTUREE);

    assertThatThrownBy(() -> enSeance.marquerPreDeliberee(MAINTENANT))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Deliberation.TRANSITION_INTERDITE);
    assertThatThrownBy(cloturee::exigerLancable)
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Deliberation.DELIBERATION_NON_MODIFIABLE);
    assertThat(cloturee.estModifiable()).isFalse();
  }

  private ReglePassage regle(String code) {
    return new ReglePassage(code, "Passage", ing1, null, null, LocalDate.of(2026, 10, 1),
        OperateurLogique.ET, List.of(new ConditionRegle(1, VariableRegle.CREDITS_ANNUELS,
            OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(60), false, null, null, null)));
  }

  /** Les transitions vers la séance et la clôture viennent avec les lots suivants. */
  private Deliberation avecStatut(StatutDeliberation statut) throws Exception {
    Deliberation d = new Deliberation(annee, ing1);
    Field champ = Deliberation.class.getDeclaredField("statut");
    champ.setAccessible(true);
    champ.set(d, statut);
    return d;
  }
}
