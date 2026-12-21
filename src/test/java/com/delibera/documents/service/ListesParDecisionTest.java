package com.delibera.documents.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.service.DonneesPV;
import com.delibera.securite.domaine.QualiteJury;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.dhatim.fastexcel.reader.Sheet;
import org.junit.jupiter.api.Test;

/** Listes par décision (décision 0026), sur des données fictives. */
class ListesParDecisionTest {

  private static final DonneesPV DONNEES = new DonneesPV(7L, "2026-2027", "ING1",
      "Ingénieur 1", "Cycle ingénieur", LocalDateTime.of(2027, 7, 20, 7, 0),
      LocalDateTime.of(2027, 7, 20, 15, 30), null, 3, List.of(),
      List.of(new DonneesPV.Membre("Paul Exemple", QualiteJury.PRESIDENT)), Map.of(),
      List.of(
          resultat("ETU-0001", "Abena", "Alice", 60, EtatDecision.ADMIS_APRES_RATTRAPAGE),
          resultat("ETU-0002", "Bello", "Bruno", 42, EtatDecision.AJOURNE),
          resultat("ETU-0003", "Chouaib", "Chloé", 60, EtatDecision.ADMIS),
          resultat("ETU-0004", "Dang", "David", 54, EtatDecision.SOUS_CONDITION),
          resultat("ETU-0005", "Ekane", "Emma", 30, EtatDecision.A_DELIBERER)),
      List.of(new DonneesPV.Decision("ETU-0004", "Dang", "David", EtatDecision.AJOURNE,
              EtatDecision.SOUS_CONDITION, "Reprise exigée", List.of("UE-MATH1", "UE-PHY1"),
              "Paul Exemple", LocalDateTime.of(2027, 7, 20, 9, 0)),
          new DonneesPV.Decision("ETU-0001", "Abena", "Alice", EtatDecision.AJOURNE,
              EtatDecision.ADMIS_APRES_RATTRAPAGE, "Progression", List.of(), "Paul Exemple",
              LocalDateTime.of(2027, 7, 20, 9, 5))),
      List.of(), List.of());

  @Test
  void lesAdmisReunissentLeRattrapageSansSignalerLaDecisionDuJury() {
    List<ListesParDecision.Liste> listes = ListesParDecision.construire(DONNEES,
        EnumSet.copyOf(ListesParDecision.ETATS));

    assertThat(listes).extracting(ListesParDecision.Liste::titre).containsExactly(
        "Liste des admis", "Liste des admis sous condition", "Liste des ajournés",
        "Liste des bloqués pour dette");
    assertThat(listes.get(0).lignes()).extracting(ListesParDecision.Ligne::numero,
            ListesParDecision.Ligne::matricule, ListesParDecision.Ligne::observation)
        .containsExactly(tuple(1, "ETU-0001", "Après rattrapage"), tuple(2, "ETU-0003", ""));
    assertThat(listes.get(1).lignes()).extracting(ListesParDecision.Ligne::observation)
        .containsExactly("UE exigées : UE-MATH1, UE-PHY1");
    assertThat(listes.get(2).lignes()).extracting(ListesParDecision.Ligne::matricule,
        ListesParDecision.Ligne::credits).containsExactly(tuple("ETU-0002", 42));
    assertThat(listes.get(3).lignes()).isEmpty();
    // Un dossier encore à délibérer ne figure sur aucune liste
    assertThat(listes).flatExtracting(ListesParDecision.Liste::lignes)
        .extracting(ListesParDecision.Ligne::matricule).doesNotContain("ETU-0005");
  }

  @Test
  void lePdfEtLeClasseurReprennentLesListes() throws Exception {
    List<ListesParDecision.Liste> listes = ListesParDecision.construire(DONNEES,
        EnumSet.copyOf(ListesParDecision.ETATS));
    String arretee = "Liste arrêtée à la clôture du 20/07/2027 à 16h30 (PV non signé)";

    Map<String, Object> variables = new HashMap<>();
    variables.put("d", DONNEES);
    variables.put("ecole", null);
    variables.put("listes", listes);
    variables.put("arretee", arretee);
    variables.put("dateGeneration", LocalDateTime.of(2027, 7, 21, 8, 0));
    variables.put("f", new FormatsDocument(ZoneId.of("Africa/Douala")));
    byte[] pdf = new RenduPdf().pdf("listes", variables);
    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isEqualTo(4);
      String texte = new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
      assertThat(texte).contains("Liste des admis", "Effectif : 2", "Abena Alice",
          "Après rattrapage", "UE exigées : UE-MATH1, UE-PHY1", "Aucun étudiant.", arretee);
      assertThat(texte).doesNotContain("Décision du jury", "Progression", "ETU-0005");
    }

    byte[] xlsx = ClasseurListes.ecrire(listes, "Délibération ING1 2026-2027 · " + arretee);
    try (ReadableWorkbook classeur = new ReadableWorkbook(new ByteArrayInputStream(xlsx))) {
      assertThat(classeur.getSheets().map(Sheet::getName)).containsExactly("Admis",
          "Admis sous condition", "Ajournés", "Bloqués pour dette");
      // Lignes numérotées à partir de 1 ; la ligne 3, vide, n'est pas lue
      Map<Integer, Row> admis = new HashMap<>();
      classeur.getFirstSheet().read().forEach(r -> admis.put(r.getRowNum(), r));
      assertThat(admis.get(1).getCellText(0)).isEqualTo("Liste des admis (2)");
      assertThat(admis.get(4).getCellText(4)).isEqualTo("Crédits validés");
      assertThat(admis.get(5).getCellAsNumber(4)).contains(new BigDecimal("60"));
      assertThat(admis.get(5).getCellText(5)).isEqualTo("Après rattrapage");
    }
  }

  private static DonneesPV.Resultat resultat(String matricule, String nom, String prenom,
      int credits, EtatDecision etat) {
    return new DonneesPV.Resultat(matricule, nom, prenom, "T1", credits, credits, 0,
        new BigDecimal("11.00"), etat, etat, false, 1);
  }
}
