package com.delibera.calcul.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.calcul.domaine.OptionRelevement;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.domaine.UEPrioritaire;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Options de relèvement (A6) et UE prioritaires (A7), sur des dossiers fictifs. */
class CasCritiquesServiceImplTest {

  private static final Reglages REGLAGES = new Reglages(60, new BigDecimal("10"),
      new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS,
      CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15, 3);

  private final ReferentielFictif ref = new ReferentielFictif();
  private final CalculServiceImpl calcul = new CalculServiceImpl();
  private final CasCritiquesServiceImpl casCritiques = new CasCritiquesServiceImpl(calcul);

  // --- A6 : options de relèvement ---

  @Test
  void paulAtteintLeSeuilEnRelevantAlgorithmique2De8Virgule5A10() {
    // 42 crédits pour un seuil de 45 : Algorithmique 2 (8,5) et Chimie (6, éliminatoire) ratés
    DossierFictif paul = dossier().ue("EC-BLOC", 42, "12").ue("EC-ALGO2", 3, "8.5")
        .ue("EC-CHIM1", 3, "6");
    SituationAcademique s = situation(paul);

    List<OptionRelevement> options = casCritiques.optionsRelevement(s, credits(45, 42),
        paul.dossier(), REGLAGES);

    assertThat(s.getCreditsAnnuels()).isEqualTo(42);
    assertThat(options).extracting(o -> o.getResultatEC().getEc().getCodeEC(),
        o -> o.getNoteActuelle().toPlainString(), o -> o.getNoteCible().toPlainString(),
        o -> o.getPointsAjoutes().toPlainString(), OptionRelevement::getCreditsObtenus,
        OptionRelevement::getRang)
        .containsExactly(tuple("EC-ALGO2", "8.50", "10", "1.50", 45, 1),
            // Lever seulement l'élimination de Chimie (7) ne valide pas son UE : pas d'option
            tuple("EC-CHIM1", "6.00", "10", "4.00", 45, 2));
  }

  @Test
  void unEcEliminatoireOffreDeuxCibles() {
    // UE-MIX : EC-MIX-1 (15) et EC-MIX-2 (6, éliminatoire), moyenne 10,5 mais UE non validée
    DossierFictif e = dossier().ue("EC-BLOC", 39, "12")
        .uePlusieursEc("EC-MIX", new int[] {3, 3}, new String[] {"15", "6"});
    SituationAcademique s = situation(e);

    List<OptionRelevement> options = casCritiques.optionsRelevement(s, credits(45, 42),
        e.dossier(), REGLAGES);

    assertThat(s.getCreditsAnnuels()).isEqualTo(42); // EC-MIX-1 capitalisé
    assertThat(options).extracting(o -> o.getResultatEC().getEc().getCodeEC(),
        o -> o.getNoteCible().toPlainString(), OptionRelevement::getCreditsObtenus,
        OptionRelevement::getRang)
        .containsExactly(tuple("EC-MIX-2", "7", 45, 1), tuple("EC-MIX-2", "10", 45, 2));
  }

  @Test
  void aucunRelevementNeSuffitSeul() {
    DossierFictif e = dossier().ue("EC-BLOC", 39, "12").ue("EC-A", 3, "8").ue("EC-B", 3, "9");
    SituationAcademique s = situation(e);

    assertThat(casCritiques.optionsRelevement(s, credits(45, 39), e.dossier(), REGLAGES))
        .isEmpty();
  }

  // --- A7 : UE prioritaires ---

  @Test
  void lesUePrioritairesSontLeMoinsDUePossiblePuisLePlusPetitEcart() {
    // 36 crédits acquis ; UE-Z (3, 9,5), UE-X (3, 9), UE-Y (6, 8) non validées
    DossierFictif e = dossier().ue("EC-BLOC", 36, "12").ue("Z", 3, "9.5").ue("X", 3, "9")
        .ue("Y", 6, "8");
    SituationAcademique s = situation(e);

    // Manque 3 : une UE suffit, la plus proche de la validation
    assertThat(prioritaires(s, e, 39)).extracting(UEPrioritaire::getRang, u -> code(u),
        UEPrioritaire::getCreditsApportes, u -> u.getEcart().toPlainString())
        .containsExactly(tuple(1, "UE-Z", 3, "0.50"));
    // Manque 6 : UE-Y seule plutôt que UE-Z et UE-X (moins d'UE, malgré un écart plus grand)
    assertThat(prioritaires(s, e, 42)).extracting(u -> code(u)).containsExactly("UE-Y");
    // Manque 9 : deux UE, UE-Z et UE-Y (écart total 2,5 contre 3), rangées par écart
    assertThat(prioritaires(s, e, 45)).extracting(UEPrioritaire::getRang, u -> code(u))
        .containsExactly(tuple(1, "UE-Z"), tuple(2, "UE-Y"));
    // Manque 13 : aucune composition ne suffit
    assertThat(prioritaires(s, e, 49)).isEmpty();
  }

  @Test
  void rienNeManqueOuConditionHorsCredits() {
    DossierFictif e = dossier().ue("EC-BLOC", 45, "12");
    SituationAcademique s = situation(e);

    assertThat(prioritaires(s, e, 45)).isEmpty();
    ConditionRegle moyenne = new ConditionRegle(1, VariableRegle.MOYENNE_ANNUELLE,
        OperateurComparaison.SUP_EGAL, BigDecimal.TEN, true, null, null, null);
    assertThatThrownBy(() -> casCritiques.uesPrioritaires(s, moyenne, e.dossier(), REGLAGES))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> casCritiques.optionsRelevement(s, moyenne, e.dossier(),
        REGLAGES)).isInstanceOf(IllegalArgumentException.class);
  }

  // --- Données fictives ---

  private DossierFictif dossier() {
    return new DossierFictif(ref, ref.ing1, ref.tc);
  }

  private SituationAcademique situation(DossierFictif e) {
    return calcul.calculerSituation(e.dossier(), REGLAGES, true);
  }

  private List<UEPrioritaire> prioritaires(SituationAcademique s, DossierFictif e, int seuil) {
    return casCritiques.uesPrioritaires(s, credits(seuil, null), e.dossier(), REGLAGES);
  }

  private static String code(UEPrioritaire u) {
    return u.getResultatUE().getMaquetteUE().getUe().getCodeUE();
  }

  private static ConditionRegle credits(int valeur, Integer seuilLimite) {
    return new ConditionRegle(1, VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL,
        BigDecimal.valueOf(valeur), true,
        seuilLimite == null ? null : BigDecimal.valueOf(seuilLimite), null, null);
  }
}
