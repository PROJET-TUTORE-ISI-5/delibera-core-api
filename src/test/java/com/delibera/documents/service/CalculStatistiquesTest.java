package com.delibera.documents.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;
import org.junit.jupiter.api.Test;

/** Statistiques (décision 0028), sur des données fictives. */
class CalculStatistiquesTest {

  private static final ResultatsDeliberation ING1 = new ResultatsDeliberation(1L, 10L, 20L,
      "2026-2027", "ING1", "Ingénieur 1", StatutDeliberation.CLOTUREE, null, null, List.of(),
      List.of(
          resultat("ETU-0001", 1L, "GI", EtatDecision.ADMIS, false),
          resultat("ETU-0002", 1L, "GI", EtatDecision.ADMIS_APRES_RATTRAPAGE, true),
          resultat("ETU-0003", 2L, "GC", EtatDecision.AJOURNE, true),
          resultat("ETU-0004", 2L, "GC", EtatDecision.SOUS_CONDITION, false)));
  private static final ResultatsDeliberation ING2 = new ResultatsDeliberation(2L, 10L, 21L,
      "2026-2027", "ING2", "Ingénieur 2", StatutDeliberation.EN_SEANCE, null, null, List.of(),
      List.of(
          resultat("ETU-0005", 1L, "GI", EtatDecision.ADMIS, false),
          resultat("ETU-0006", 1L, "GI", EtatDecision.A_DELIBERER, false)));

  @Test
  void leTauxRapporteLesAdmisAuxDeliberesEtUneSeanceRendLesChiffresProvisoires() {
    Statistiques stats = CalculStatistiques.calculer(List.of(ING1, ING2), null);

    assertThat(stats.provisoire()).isTrue();
    // Synthèse : 6 situations, 5 délibérées, 3 admis (dont 1 après rattrapage) → 60 %
    assertThat(stats.synthese()).extracting(Statistiques.Ligne::effectif,
            Statistiques.Ligne::deliberes, Statistiques.Ligne::admis,
            Statistiques.Ligne::decisionsJury)
        .containsExactly(6, 5, 3, 2);
    assertThat(stats.synthese().tauxAdmission()).isEqualByComparingTo("60.0");
    assertThat(stats.parNiveau()).extracting(Statistiques.Ligne::niveau,
            Statistiques.Ligne::provisoire, l -> l.tauxAdmission().toPlainString())
        .containsExactly(tuple("ING1", false, "50.0"), tuple("ING2", true, "100.0"));
    assertThat(stats.parFiliere()).extracting(Statistiques.Ligne::niveau,
            Statistiques.Ligne::filiere, Statistiques.Ligne::effectif)
        .containsExactly(tuple("ING1", "GC", 2), tuple("ING1", "GI", 2),
            tuple("ING2", "GI", 2));
  }

  @Test
  void leFiltreParFiliereNeGardeQueSesEtudiants() {
    Statistiques stats = CalculStatistiques.calculer(List.of(ING1), 2L);

    assertThat(stats.provisoire()).isFalse();
    assertThat(stats.synthese().effectif()).isEqualTo(2);
    assertThat(stats.synthese().tauxAdmission()).isEqualByComparingTo("0.0");
    assertThat(stats.synthese().repartition()).containsOnlyKeys(EtatDecision.AJOURNE,
        EtatDecision.SOUS_CONDITION);
    assertThat(CalculStatistiques.taux(0, 0)).isNull();
  }

  @Test
  void leClasseurCalculeLesTauxParFormuleEtNeDonneLesDecisionsQuAvecLeDossier()
      throws Exception {
    Statistiques stats = CalculStatistiques.calculer(List.of(ING1, ING2), null);

    byte[] sansDossier = ClasseurStatistiques.ecrire(stats, "Source", null);
    try (ReadableWorkbook classeur =
        new ReadableWorkbook(new ByteArrayInputStream(sansDossier))) {
      assertThat(classeur.getSheets().map(Sheet::getName))
          .containsExactly("Synthèse", "Par niveau", "Par filière");
      Map<Integer, Row> parNiveau = lignes(classeur.getSheets().toList().get(1));
      assertThat(parNiveau.get(4).getCellText(2)).isEqualTo("Statut");
      assertThat(parNiveau.get(5).getCellAsNumber(3)).hasValueSatisfying(
          n -> assertThat(n).isEqualByComparingTo("4"));
      // Année, Niveau, Statut, Effectif, Délibérés (E), Admis (F), après rattrapage (G)…
      assertThat(parNiveau.get(5).getCell(12).getFormula())
          .isEqualTo("IF(E5=0,\"\",(F5+G5)/E5)");
    }

    byte[] avecDossier = ClasseurStatistiques.ecrire(stats, "Source", List.of(
        new ClasseurStatistiques.DecisionJury("2026-2027", "ING1", ING1.resultats().get(2))));
    try (ReadableWorkbook classeur =
        new ReadableWorkbook(new ByteArrayInputStream(avecDossier))) {
      List<Sheet> feuilles = classeur.getSheets().toList();
      assertThat(feuilles).extracting(Sheet::getName).last().isEqualTo("Décisions du jury");
      Map<Integer, Row> decisions = lignes(feuilles.get(3));
      assertThat(decisions.get(5).getCellText(2)).isEqualTo("ETU-0003");
      assertThat(decisions.get(5).getCellText(6)).isEqualTo("Ajourné");
      assertThat(decisions.get(5).getCellText(7)).isEqualTo("Motif ETU-0003");
    }
    assertThat(ClasseurStatistiques.cellule(0, 0)).isEqualTo("A1");
    assertThat(ClasseurStatistiques.cellule(4, 27)).isEqualTo("AB5");
  }

  private static Map<Integer, Row> lignes(Sheet feuille) throws Exception {
    Map<Integer, Row> lignes = new HashMap<>();
    feuille.read().forEach(r -> lignes.put(r.getRowNum(), r));
    return lignes;
  }

  private static ResultatsDeliberation.Resultat resultat(String matricule, Long filiereId,
      String filiere, EtatDecision retenu, boolean jury) {
    return new ResultatsDeliberation.Resultat(matricule, "Exemple", matricule, filiereId,
        filiere, EtatDecision.ADMIS, retenu, jury, jury ? "Motif " + matricule : null, 60, 60, 0,
        List.of());
  }
}
