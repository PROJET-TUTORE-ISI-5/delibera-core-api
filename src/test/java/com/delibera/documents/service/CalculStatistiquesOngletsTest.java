package com.delibera.documents.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation.Resultat;
import com.delibera.deliberation.service.ResultatsDeliberation.Seuil;
import com.delibera.deliberation.service.ResultatsDeliberation.Ue;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Statistiques « UE et rattrapage » et « Décisions du jury » (décision 0031), fictives. */
class CalculStatistiquesOngletsTest {

  private static final LocalDateTime CLOTURE = LocalDateTime.of(2027, 7, 17, 10, 0);

  // ING1 clôturée : UE-A (4 crédits) et UE-B (3 crédits)
  private static final ResultatsDeliberation ING1 = new ResultatsDeliberation(1L, 10L, 20L,
      "2026-2027", "ING1", "Ingénieur 1", StatutDeliberation.CLOTUREE, "Paule Exemple",
      CLOTURE, List.of(new Seuil(new BigDecimal("45"), new BigDecimal("42"))), List.of(
          // Au rattrapage en UE-B, validée : 40 → 43, admis après rattrapage
          resultat("E1", 1L, EtatDecision.ADMIS_APRES_RATTRAPAGE,
              EtatDecision.ADMIS_APRES_RATTRAPAGE, 43, 40, 0, ue("A", true, true, false), ue("B", true, false, true)),
          // Au rattrapage en UE-A, non validée ; à délibérer, le jury admet après un relèvement
          resultat("E2", 2L, EtatDecision.A_DELIBERER, EtatDecision.ADMIS, 42, 42, 1,
              ue("A", false, false, true), ue("B", true, true, false)),
          // Sans rattrapage ; proposition modifiée par le jury, sans relèvement
          resultat("E3", 1L, EtatDecision.AJOURNE, EtatDecision.SOUS_CONDITION, 30, 30, 0,
              ue("A", false, false, false), ue("B", true, true, false)),
          // Calculée avant la décision 0031 : pas d'avant/après
          resultat("E4", 1L, EtatDecision.ADMIS, EtatDecision.ADMIS, 60, null, 0,
              new Ue(1L, "UE-A", "UE A", "ING1", 4, true, null, null))));

  // ING2 en séance : deux règles aux seuils différents
  private static final ResultatsDeliberation ING2 = new ResultatsDeliberation(2L, 10L, 21L,
      "2026-2027", "ING2", "Ingénieur 2", StatutDeliberation.EN_SEANCE, null, null,
      List.of(new Seuil(new BigDecimal("45"), null), new Seuil(new BigDecimal("50"), null)),
      List.of(resultat("E5", 1L, EtatDecision.A_DELIBERER, EtatDecision.A_DELIBERER, 40, 40, 0,
          ue("A", false, false, false))));

  @Test
  void leRattrapageCompteLesUePresenteesEtLesCreditsAvantApres() {
    StatistiquesRattrapage stats = CalculStatistiquesRattrapage.calculer(List.of(ING1, ING2),
        null);

    assertThat(stats.provisoire()).isTrue();
    assertThat(stats.deliberes()).isEqualTo(4); // E5 reste à délibérer
    assertThat(stats.etudiantsAuRattrapage()).isEqualTo(2);
    assertThat(stats.uesPresentees()).isEqualTo(2);
    assertThat(stats.uesValidees()).isEqualTo(1);
    assertThat(stats.admisGraceAuRattrapage()).isEqualTo(1);
    assertThat(stats.creditsGagnesMoyenne()).isEqualByComparingTo("1.5"); // (3 + 0) / 2
    assertThat(stats.issue()).containsExactlyInAnyOrderEntriesOf(Map.of(
        EtatDecision.ADMIS_APRES_RATTRAPAGE, 1, EtatDecision.ADMIS, 1));
    assertThat(stats.situationsNonRenseignees()).isEqualTo(1);
    assertThat(stats.parNiveau()).extracting(StatistiquesRattrapage.Niveau::niveau,
            StatistiquesRattrapage.Niveau::etudiantsAuRattrapage,
            StatistiquesRattrapage.Niveau::creditsAvant,
            StatistiquesRattrapage.Niveau::creditsApres, StatistiquesRattrapage.Niveau::seuil)
        .containsExactly(
            tuple("ING1", 2, new BigDecimal("41.0"), new BigDecimal("42.5"),
                new BigDecimal("45")),
            tuple("ING2", 0, null, null, null));
    // UE-A : 4 inscrits renseignés (E1, E2, E3, E5), 1 validée en SN et après ; UE-B : 3
    assertThat(stats.ues()).extracting(StatistiquesRattrapage.Ue::code,
            StatistiquesRattrapage.Ue::inscrits, StatistiquesRattrapage.Ue::presentesAuRattrapage,
            StatistiquesRattrapage.Ue::tauxSessionNormale, StatistiquesRattrapage.Ue::tauxFinal)
        .containsExactly(
            tuple("UE-A", 4, 1, new BigDecimal("25.0"), new BigDecimal("25.0")),
            tuple("UE-B", 3, 1, new BigDecimal("66.7"), new BigDecimal("100.0")));
  }

  @Test
  void leFiltreDeFiliereNeGardeQueSesEtudiants() {
    StatistiquesRattrapage stats = CalculStatistiquesRattrapage.calculer(List.of(ING1), 2L);

    assertThat(stats.etudiantsAuRattrapage()).isEqualTo(1);
    assertThat(stats.admisGraceAuRattrapage()).isZero();
    assertThat(CalculStatistiquesJury.calculer(List.of(ING1), 2L).casADeliberer()).isEqualTo(1);
  }

  @Test
  void leJuryDistingueLesCasADelibererEtLesPropositionsModifiees() {
    StatistiquesJury stats = CalculStatistiquesJury.calculer(List.of(ING1, ING2), null);

    assertThat(stats.provisoire()).isTrue();
    assertThat(stats.casADeliberer()).isEqualTo(2); // E2, E5
    assertThat(stats.propositionsDefinitives()).isEqualTo(3); // E1, E3, E4
    assertThat(stats.propositionsConfirmees()).isEqualTo(2);
    assertThat(stats.propositionsModifiees()).isEqualTo(1); // E3
    assertThat(stats.modifieesAvecRelevement()).isZero();
    assertThat(stats.relevements()).isEqualTo(1);
    assertThat(stats.etudiantsReleves()).isEqualTo(1);
    assertThat(stats.casParNiveau()).extracting(StatistiquesJury.Cas::niveau,
            StatistiquesJury.Cas::repartition)
        .containsExactly(tuple("ING1", Map.of(EtatDecision.ADMIS, 1)),
            tuple("ING2", Map.of(EtatDecision.A_DELIBERER, 1)));
    assertThat(stats.deliberations()).extracting(StatistiquesJury.Deliberation::niveau,
            StatistiquesJury.Deliberation::president, StatistiquesJury.Deliberation::casExamines,
            StatistiquesJury.Deliberation::admisParLeJury,
            StatistiquesJury.Deliberation::dateCloture)
        .containsExactly(tuple("ING1", "Paule Exemple", 1, 1, CLOTURE),
            tuple("ING2", null, 1, 0, null));
    assertThat(stats.deliberations().get(1).seuils()).hasSize(2);
  }

  private static Ue ue(String code, boolean validee, boolean sessionNormale,
      boolean rattrapage) {
    return new Ue(code.equals("A") ? 1L : 2L, "UE-" + code, "UE " + code, "ING1",
        code.equals("A") ? 4 : 3, validee, sessionNormale, rattrapage);
  }

  private static Resultat resultat(String matricule, Long filiereId, EtatDecision proposition,
      EtatDecision retenu, int credits, Integer creditsSessionNormale, int relevements,
      Ue... ues) {
    boolean jury = retenu != proposition;
    return new Resultat(matricule, "Exemple", matricule, filiereId, "F" + filiereId,
        proposition, retenu, jury, jury ? "Motif" : null, credits, creditsSessionNormale,
        relevements, List.of(ues));
  }
}
