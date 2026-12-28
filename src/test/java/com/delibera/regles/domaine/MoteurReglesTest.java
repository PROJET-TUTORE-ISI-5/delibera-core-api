package com.delibera.regles.domaine;

import static com.delibera.regles.domaine.OperateurComparaison.DIFFERENT;
import static com.delibera.regles.domaine.OperateurComparaison.EGAL;
import static com.delibera.regles.domaine.OperateurComparaison.INF;
import static com.delibera.regles.domaine.OperateurComparaison.INF_EGAL;
import static com.delibera.regles.domaine.OperateurComparaison.SUP;
import static com.delibera.regles.domaine.OperateurComparaison.SUP_EGAL;
import static com.delibera.regles.fixtures.ReferentielFictif.credits;
import static com.delibera.regles.fixtures.ReferentielFictif.sansDette;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.regles.fixtures.ReferentielFictif;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Moteur de règles (SPEC, sections 6 et 13) : opérateurs, variables, ET et OU, seuil limite. */
class MoteurReglesTest {

  private final ReferentielFictif ref = new ReferentielFictif();

  private static ContexteEvaluation etudiant(int creditsAnnuels) {
    return new ContexteEvaluation(creditsAnnuels, 0, Map.of(), null, Set.of());
  }

  @ParameterizedTest(name = "{0} {1} {2} : {3}")
  @CsvSource({
      "45, SUP_EGAL, 45, true", "44, SUP_EGAL, 45, false",
      "46, SUP, 45, true", "45, SUP, 45, false",
      "45, INF_EGAL, 45, true", "46, INF_EGAL, 45, false",
      "44, INF, 45, true", "45, INF, 45, false",
      "0, EGAL, 0, true", "1, EGAL, 0, false",
      "1, DIFFERENT, 0, true", "0, DIFFERENT, 0, false"})
  void chaqueOperateurCompareLaValeurObservee(String observee, OperateurComparaison op,
      String attendue, boolean attendu) {
    // Étant donné / Quand / Alors : l'égalité exacte au seuil satisfait >= (T01)
    assertThat(op.evaluer(new BigDecimal(observee), new BigDecimal(attendue))).isEqualTo(attendu);
  }

  @Test
  void uneValeurAbsenteNeSatisfaitAucuneCondition() {
    assertThat(SUP_EGAL.evaluer(null, BigDecimal.TEN)).isFalse();
    assertThat(DIFFERENT.evaluer(null, BigDecimal.TEN)).isFalse();
  }

  @Test
  void leSeuilLimiteResteEnDecaDeLaValeur() {
    BigDecimal valeur = BigDecimal.valueOf(45);
    assertThat(SUP_EGAL.seuilLimiteCoherent(valeur, BigDecimal.valueOf(42))).isTrue();
    assertThat(SUP.seuilLimiteCoherent(valeur, valeur)).isFalse();
    assertThat(INF_EGAL.seuilLimiteCoherent(valeur, BigDecimal.valueOf(48))).isTrue();
    assertThat(INF.seuilLimiteCoherent(valeur, BigDecimal.valueOf(42))).isFalse();
    assertThat(EGAL.seuilLimiteCoherent(valeur, valeur)).isFalse();
    assertThat(EGAL.getSymbole()).isEqualTo("=");
  }

  @Test
  void chaqueVariableLitSaValeurDansLeContexte() {
    // Étant donné un étudiant avec une dette sur Ing 1, une UE validée et une moyenne
    ContexteEvaluation ctx = new ContexteEvaluation(42, 102, Map.of(11L, 6),
        new BigDecimal("11.25"), Set.of(71L));

    // Alors chaque variable lit la bonne valeur
    assertThat(ctx.valeurDe(VariableRegle.CREDITS_ANNUELS, null, null)).isEqualByComparingTo("42");
    assertThat(ctx.valeurDe(VariableRegle.CREDITS_CUMULES, null, null)).isEqualByComparingTo("102");
    assertThat(ctx.valeurDe(VariableRegle.DETTE_NIVEAU, 11L, null)).isEqualByComparingTo("6");
    assertThat(ctx.valeurDe(VariableRegle.DETTE_NIVEAU, 12L, null)).isEqualByComparingTo("0");
    assertThat(ctx.valeurDe(VariableRegle.UE_VALIDEE, null, 71L)).isEqualByComparingTo("1");
    assertThat(ctx.valeurDe(VariableRegle.UE_VALIDEE, null, 72L)).isEqualByComparingTo("0");
    assertThat(ctx.valeurDe(VariableRegle.MOYENNE_ANNUELLE, null, null))
        .isEqualByComparingTo("11.25");
  }

  @Test
  void unContexteSansDetteNiUeEstVide() {
    ContexteEvaluation ctx = new ContexteEvaluation(0, 0, null, null, null);
    assertThat(ctx.dettesParNiveau()).isEmpty();
    assertThat(ctx.uesValidees()).isEmpty();
  }

  @Test
  void quaranteDeuxCreditsAtteignentLeSeuilLimiteDeQuaranteDeux() {
    // Étant donné crédits annuels >= 45, dérogeable, seuil limite 42
    ConditionRegle condition = credits(1, SUP_EGAL, 45, true, 42);

    // Alors 42 crédits échouent mais restent dans la marge du jury ; 41 non
    assertThat(condition.estSatisfaite(etudiant(42))).isFalse();
    assertThat(condition.atteintSeuilLimite(etudiant(42))).isTrue();
    assertThat(condition.atteintSeuilLimite(etudiant(41))).isFalse();
  }

  @Test
  void laMargeDUneConditionEgaleSuitLeSensDuSeuilLimite() {
    // « crédits = 120 (dér. 115) » : marge de 115 à 119 (décision 0043)
    ConditionRegle egal = credits(1, EGAL, 120, true, 115);
    assertThat(egal.estSatisfaite(etudiant(117))).isFalse();
    assertThat(egal.atteintSeuilLimite(etudiant(117))).isTrue();
    assertThat(egal.atteintSeuilLimite(etudiant(115))).isTrue();
    assertThat(egal.atteintSeuilLimite(etudiant(114))).isFalse();
    // Seuil limite au-dessus de la valeur : marge vers le haut
    ConditionRegle versLeHaut = credits(1, EGAL, 6, true, 9);
    assertThat(versLeHaut.atteintSeuilLimite(etudiant(8))).isTrue();
    assertThat(versLeHaut.atteintSeuilLimite(etudiant(10))).isFalse();
    // Les autres opérateurs gardent leur strictness
    assertThat(credits(1, SUP, 45, true, 42).atteintSeuilLimite(etudiant(42))).isFalse();
    assertThat(credits(1, INF_EGAL, 6, true, 9).atteintSeuilLimite(etudiant(9))).isTrue();
  }

  @Test
  void uneConditionDifferenteNAPasDeSeuilLimite() {
    assertThatThrownBy(() -> credits(1, DIFFERENT, 45, true, 42))
        .extracting("code").isEqualTo(ConditionRegle.SEUIL_LIMITE_INVALIDE);
  }

  @Test
  void uneConditionDerogeableSansSeuilNOuvreAucuneMarge() {
    // T02 : dérogeable sans seuil limite, l'étudiant qui échoue est ajourné
    assertThat(credits(1, SUP_EGAL, 45, true, null).atteintSeuilLimite(etudiant(44))).isFalse();
    assertThat(credits(1, SUP_EGAL, 45, false, null).atteintSeuilLimite(etudiant(44))).isFalse();
  }

  @Test
  void enETToutesLesConditionsDoiventEtreSatisfaites() {
    // Étant donné crédits >= 45 (dérogeable) ET aucune dette sur Ing 1
    ReglePassage regle = regle(OperateurLogique.ET,
        credits(1, SUP_EGAL, 45, true, 42), sansDette(2, ref.ing1));

    // Quand un étudiant a 42 crédits et aucune dette
    ResultatEvaluation resultat = regle.evaluer(etudiant(42));

    // Alors la règle échoue sur la seule condition de crédits, dérogeable
    assertThat(resultat.satisfaite()).isFalse();
    assertThat(resultat.echecs()).extracting(ConditionRegle::getOrdre).containsExactly(1);
    assertThat(resultat.echecsNonDerogeables()).isEmpty();

    // Et avec une dette, l'échec non dérogeable apparaît
    ResultatEvaluation endette = regle.evaluer(
        new ContexteEvaluation(45, 0, Map.of(11L, 3), null, Set.of()));
    assertThat(endette.satisfaite()).isFalse();
    assertThat(endette.echecsNonDerogeables()).extracting(ConditionRegle::getOrdre)
        .containsExactly(2);
    assertThat(regle.evaluer(etudiant(45)).satisfaite()).isTrue();
  }

  @Test
  void enOUUneSeuleConditionSuffit() {
    ReglePassage regle = regle(OperateurLogique.OU,
        credits(1, SUP_EGAL, 45, false, null), credits(2, SUP_EGAL, 60, false, null));

    ResultatEvaluation resultat = regle.evaluer(etudiant(50));

    assertThat(resultat.satisfaite()).isTrue();
    assertThat(resultat.echecs()).extracting(ConditionRegle::getOrdre).containsExactly(2);
    assertThat(regle.evaluer(etudiant(44)).satisfaite()).isFalse();
  }

  private ReglePassage regle(OperateurLogique combinaison, ConditionRegle... conditions) {
    return new ReglePassage("ING-N1-N2", "Passage", ref.ing1, null, null,
        LocalDate.of(2026, 10, 1), combinaison, List.of(conditions));
  }
}
