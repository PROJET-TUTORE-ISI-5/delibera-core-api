package com.delibera.regles.domaine;

import static com.delibera.regles.domaine.OperateurComparaison.INF_EGAL;
import static com.delibera.regles.domaine.OperateurComparaison.SUP_EGAL;
import static com.delibera.regles.fixtures.ReferentielFictif.credits;
import static com.delibera.regles.fixtures.ReferentielFictif.sansDette;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.regles.fixtures.ReferentielFictif;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Règle de passage et conditions (CU02 ; SPEC, sections 5, 7 et 13). */
class ReglePassageTest {

  private static final LocalDate EFFET = LocalDate.of(2026, 10, 1);
  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 9, 20, 8, 0);

  private final ReferentielFictif ref = new ReferentielFictif();

  @Test
  void unSeuilLimiteSurUneConditionNonDerogeableEstRefuse() {
    assertThatThrownBy(() -> credits(1, SUP_EGAL, 45, false, 42))
        .extracting("code").isEqualTo(ConditionRegle.SEUIL_LIMITE_SANS_DEROGATION);
  }

  @Test
  void unSeuilLimiteEgalALaValeurEstRefuse() {
    // 42 est permis pour une condition à 45, mais pas 45
    assertThatThrownBy(() -> credits(1, SUP_EGAL, 45, true, 45))
        .extracting("code").isEqualTo(ConditionRegle.SEUIL_LIMITE_INVALIDE);
    assertThatThrownBy(() -> credits(1, INF_EGAL, 45, true, 42))
        .extracting("code").isEqualTo(ConditionRegle.SEUIL_LIMITE_INVALIDE);
  }

  @Test
  void uneDetteDesigneUnNiveauEtUneUeValideeUneUe() {
    assertThatThrownBy(() -> new ConditionRegle(1, VariableRegle.DETTE_NIVEAU,
        OperateurComparaison.EGAL, BigDecimal.ZERO, false, null, null, null))
        .extracting("code").isEqualTo(ConditionRegle.CONDITION_INCOMPLETE);
    assertThatThrownBy(() -> new ConditionRegle(1, VariableRegle.UE_VALIDEE,
        OperateurComparaison.EGAL, BigDecimal.ONE, false, null, null, null))
        .extracting("code").isEqualTo(ConditionRegle.CONDITION_INCOMPLETE);
    assertThatThrownBy(() -> new ConditionRegle(1, VariableRegle.CREDITS_ANNUELS,
        SUP_EGAL, BigDecimal.TEN, false, null, ref.ing1, null))
        .extracting("code").isEqualTo(ConditionRegle.CONDITION_INCOMPLETE);
    assertThatThrownBy(() -> new ConditionRegle(1, VariableRegle.CREDITS_ANNUELS,
        SUP_EGAL, BigDecimal.TEN, false, null, null, ref.ue))
        .extracting("code").isEqualTo(ConditionRegle.CONDITION_INCOMPLETE);
    assertThatThrownBy(() -> new ConditionRegle(1, null, SUP_EGAL, BigDecimal.TEN, false, null,
        null, null)).extracting("code").isEqualTo(ConditionRegle.CONDITION_INCOMPLETE);

    ConditionRegle ue = new ConditionRegle(1, VariableRegle.UE_VALIDEE,
        OperateurComparaison.EGAL, BigDecimal.ONE, false, null, null, ref.ue);
    assertThat(ue.getUe()).isSameAs(ref.ue);
  }

  @Test
  void uneRegleAAuMoinsUneCondition() {
    assertThatThrownBy(() -> new ReglePassage("R", "R", ref.ing1, null, null, EFFET,
        OperateurLogique.ET, List.of()))
        .extracting("code").isEqualTo(ReglePassage.CONDITIONS_OBLIGATOIRES);
  }

  @Test
  void laPorteeRespecteLeReferentiel() {
    // ISI ne couvre pas Ing 1
    assertThatThrownBy(() -> regle(ref.isi, null))
        .extracting("code").isEqualTo(ReglePassage.FILIERE_NE_COUVRE_PAS_NIVEAU);
    // GL n'est pas une spécialité du Tronc commun
    assertThatThrownBy(() -> new ReglePassage("R", "R", ref.ing1, ref.troncCommun, ref.gl, EFFET,
        OperateurLogique.ET, List.of(credits(1, SUP_EGAL, 45, false, null))))
        .extracting("code").isEqualTo(ReglePassage.SPECIALITE_HORS_FILIERE);
    // Une spécialité sans filière n'a pas de sens
    assertThatThrownBy(() -> new ReglePassage("R", "R", ref.ing3, null, ref.gl, EFFET,
        OperateurLogique.ET, List.of(credits(1, SUP_EGAL, 45, false, null))))
        .extracting("code").isEqualTo(ReglePassage.SPECIALITE_HORS_FILIERE);

    ReglePassage gl = new ReglePassage("R", "R", ref.ing3, ref.isi, ref.gl, EFFET,
        OperateurLogique.ET, List.of(credits(1, SUP_EGAL, 45, false, null)));
    assertThat(gl.getPrecision()).isEqualTo(3);
    assertThat(regle(ref.troncCommun, null).getPrecision()).isEqualTo(2);
    assertThat(regle(null, null).getPrecision()).isEqualTo(1);
  }

  @Test
  void unBrouillonSeReviseEtGardeLesConditionsDeMemeRang() {
    // Étant donné un brouillon à deux conditions
    ReglePassage regle = new ReglePassage("ING-N1-N2", "Passage", ref.ing1, null, null, EFFET,
        OperateurLogique.ET, List.of(credits(1, SUP_EGAL, 45, true, 42), sansDette(2, ref.ing1)));
    ConditionRegle premiere = regle.getConditions().getFirst();

    // Quand on le révise avec une seule condition, en OU
    regle.reviser("Passage révisé", EFFET.plusYears(1), OperateurLogique.OU,
        List.of(credits(1, SUP_EGAL, 48, true, 44)));

    // Alors la condition de rang 1 est la même, modifiée ; la seconde est retirée
    assertThat(regle.getConditions()).containsExactly(premiere);
    assertThat(premiere.getValeur()).isEqualByComparingTo("48");
    assertThat(premiere.getSeuilLimite()).isEqualByComparingTo("44");
    assertThat(premiere.getRegle()).isSameAs(regle);
    assertThat(regle.getCombinaison()).isEqualTo(OperateurLogique.OU);
    assertThat(regle.getLibelle()).isEqualTo("Passage révisé");

    // Et une condition ajoutée est rattachée à la règle
    regle.reviser("Passage", EFFET, OperateurLogique.ET,
        List.of(credits(1, SUP_EGAL, 45, true, 42), sansDette(2, ref.ing1)));
    assertThat(regle.getConditions()).hasSize(2);
    assertThat(regle.getConditions().get(1).getRegle()).isSameAs(regle);
    assertThat(regle.getConditions().get(1).getNiveau()).isSameAs(ref.ing1);
  }

  @Test
  void uneRegleActiveNeSeModifiePlusEtDonneUneNouvelleVersion() {
    // Étant donné une règle active
    ReglePassage v1 = regle(null, null);
    v1.activer(MAINTENANT);
    assertThat(v1.getStatut()).isEqualTo(StatutVersion.ACTIVE);
    assertThat(v1.getDateActivation()).isEqualTo(MAINTENANT);
    assertThat(v1.estModifiable()).isFalse();

    // Alors elle ne se modifie plus et ne s'active pas deux fois
    assertThatThrownBy(() -> v1.reviser("X", EFFET, OperateurLogique.ET,
        List.of(credits(1, SUP_EGAL, 45, false, null))))
        .extracting("code").isEqualTo(ReglePassage.REGLE_NON_MODIFIABLE);
    assertThatThrownBy(() -> v1.activer(MAINTENANT))
        .extracting("code").isEqualTo(ReglePassage.REGLE_NON_ACTIVABLE);

    // Quand on en crée la version 2 (T09)
    ReglePassage v2 = v1.nouvelleVersion(2);

    // Alors c'est un brouillon de même code et de même portée, aux conditions copiées
    assertThat(v2.getVersion()).isEqualTo(2);
    assertThat(v2.getStatut()).isEqualTo(StatutVersion.BROUILLON);
    assertThat(v2.getCode()).isEqualTo(v1.getCode());
    assertThat(v2.memePortee(v1)).isTrue();
    assertThat(v2.getConditions()).hasSize(1).doesNotContainAnyElementsOf(v1.getConditions());
    assertThat(v2.getConditions().getFirst().getValeur()).isEqualByComparingTo("45");
    assertThat(v2.getDateActivation()).isNull();
    // Son code et sa portée ne changent plus
    assertThatThrownBy(() -> v2.definirPortee("AUTRE", ref.ing2, null, null))
        .extracting("code").isEqualTo(ReglePassage.REGLE_NON_MODIFIABLE);

    v1.archiver();
    assertThat(v1.getStatut()).isEqualTo(StatutVersion.ARCHIVEE);
  }

  @Test
  void deuxReglesDeFilieresDifferentesNOntPasLaMemePortee() {
    ReglePassage generale = regle(null, null);
    ReglePassage tc = regle(ref.troncCommun, null);
    assertThat(generale.memePortee(tc)).isFalse();
    assertThat(generale.memePortee(regle(null, null))).isTrue();
  }

  private ReglePassage regle(Filiere filiere,
      Specialite specialite) {
    return new ReglePassage("ING-N1-N2", "Passage", ref.ing1, filiere, specialite, EFFET,
        OperateurLogique.ET, List.of(credits(1, SUP_EGAL, 45, true, 42)));
  }
}
