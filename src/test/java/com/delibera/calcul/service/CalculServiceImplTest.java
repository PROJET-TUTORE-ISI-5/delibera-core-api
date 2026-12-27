package com.delibera.calcul.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.UE;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.TraitementAbsence;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * Notes d'EC (A3), résultats d'UE, crédits et dettes (A4), sur des données fictives :
 * UE-INF1 (ING1) = EC-ALGO1 (4 crédits, CC 40 % et SN 60 %) et EC-PROG1 (3 crédits, SN 100 %,
 * rattrapage) ; UE-MAT2 (ING2) = EC-ANA2 (5 crédits, SN 100 %).
 */
class CalculServiceImplTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Enseignement algo = ref.maquetteInfo.getEnseignements().get(0);
  private final Enseignement prog = ref.maquetteInfo.getEnseignements().get(1);
  private final MaquetteUE maquetteMat = maquetteMat();
  private final Enseignement ana = maquetteMat.getEnseignements().getFirst();
  private final AtomicLong ids = new AtomicLong(1000L);
  private final CalculServiceImpl calcul = new CalculServiceImpl();

  // --- A3 : note d'un EC ---

  @Test
  void laNoteDUnEcEstLaMoyennePondereeDeSesEvaluations() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), algo, MotifInscriptionEC.NORMAL);

    ResultatEC r = calcul.calculerNoteEC(ip, List.of(note(ip, "CC", "12"),
        note(ip, "SN", "8")), null, reglages(), true);

    assertThat(r.getNoteEC()).isEqualByComparingTo("9.60");
    assertThat(r.isValide()).isFalse();
    assertThat(r.isEliminatoire()).isFalse();
  }

  @Test
  void leRattrapageRemplaceLaSessionNormaleMemePlusBasOuGardeLaMeilleure() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), prog, MotifInscriptionEC.NORMAL);
    List<Note> notes = List.of(note(ip, "SN", "14"), note(ip, "Rattrapage", "9"));

    assertThat(calcul.calculerNoteEC(ip, notes, null, reglages(), true).getNoteEC())
        .isEqualByComparingTo("9.00");
    assertThat(calcul.calculerNoteEC(ip, notes, null,
        reglages(ModeRattrapage.MEILLEURE_NOTE, CombinaisonCC.MOYENNE, TraitementAbsence.ZERO),
        true).getNoteEC()).isEqualByComparingTo("14.00");
    // Sans le rattrapage (second calcul de A5)
    assertThat(calcul.calculerNoteEC(ip, notes, null, reglages(), false).getNoteEC())
        .isEqualByComparingTo("14.00");
  }

  @Test
  void plusieursCcSeCombinentParMoyenneOuMeilleureNote() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), algo, MotifInscriptionEC.NORMAL);
    List<Note> notes = List.of(note(ip, "CC", "10"), note(ip, "CC", "16"), note(ip, "SN", "10"));

    // (13 x 40 + 10 x 60) / 100 ; (16 x 40 + 10 x 60) / 100
    assertThat(calcul.calculerNoteEC(ip, notes, null, reglages(), true).getNoteEC())
        .isEqualByComparingTo("11.20");
    assertThat(calcul.calculerNoteEC(ip, notes, null,
        reglages(ModeRattrapage.REMPLACE_SN, CombinaisonCC.MEILLEURE_NOTE,
            TraitementAbsence.ZERO), true).getNoteEC()).isEqualByComparingTo("12.40");
  }

  @Test
  void lesAbsencesLaFraudeEtLaDispenseSuiventLeurTraitement() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), algo, MotifInscriptionEC.NORMAL);
    Note cc = note(ip, "CC", "12");

    // ABSENT : 0 avec ZERO, EC incomplet avec NON_EVALUE
    List<Note> absent = List.of(cc, statut(ip, "SN", StatutNote.ABSENT));
    assertThat(calcul.calculerNoteEC(ip, absent, null, reglages(), true).getNoteEC())
        .isEqualByComparingTo("4.80");
    assertThat(calcul.calculerNoteEC(ip, absent, null, reglages(ModeRattrapage.REMPLACE_SN,
        CombinaisonCC.MOYENNE, TraitementAbsence.NON_EVALUE), true).estIncomplet()).isTrue();
    // ABSENT_JUSTIFIE : incomplet ; FRAUDE : 0 (décision 0013)
    assertThat(calcul.calculerNoteEC(ip, List.of(cc, statut(ip, "SN",
        StatutNote.ABSENT_JUSTIFIE)), null, reglages(), true).estIncomplet()).isTrue();
    assertThat(calcul.calculerNoteEC(ip, List.of(cc, statut(ip, "SN", StatutNote.FRAUDE)),
        null, reglages(), true).getNoteEC()).isEqualByComparingTo("4.80");
    // DISPENSE : le poids du CC est redistribué sur la SN
    assertThat(calcul.calculerNoteEC(ip, List.of(statut(ip, "CC", StatutNote.DISPENSE),
        note(ip, "SN", "11")), null, reglages(), true).getNoteEC())
        .isEqualByComparingTo("11.00");
    // Note manquante : incomplet
    assertThat(calcul.calculerNoteEC(ip, List.of(cc), null, reglages(), true).estIncomplet())
        .isTrue();
  }

  @Test
  void laNoteNEstArrondieQuUneFoisALaFin() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), algo, MotifInscriptionEC.NORMAL);

    // CC = (9,99 + 10) / 2 = 9,995 sans arrondi intermédiaire ; SN dispensée
    ResultatEC r = calcul.calculerNoteEC(ip, List.of(note(ip, "CC", "9.99"),
        note(ip, "CC", "10"), statut(ip, "SN", StatutNote.DISPENSE)), null, reglages(), true);

    assertThat(r.getNoteEC()).isEqualByComparingTo("10.00");
    assertThat(r.isValide()).isTrue();
  }

  @Test
  void uneNoteReleveeEstRetenueSansModifierLaNoteCalculee() {
    InscriptionPedagogique ip = ip(inscription(ref.ing1), prog, MotifInscriptionEC.NORMAL);

    ResultatEC r = calcul.calculerNoteEC(ip, List.of(note(ip, "SN", "8.5")),
        new BigDecimal("10"), reglages(), true);

    assertThat(r.getNoteEC()).isEqualByComparingTo("8.50");
    assertThat(r.noteRetenue()).isEqualByComparingTo("10");
    assertThat(r.isValide()).isTrue();
  }

  // --- A4 : résultats d'UE, crédits, dettes ---

  @Test
  void uneUeValideeDonneTousSesCredits() {
    SituationAcademique s = situation(inscription(ref.ing1), "12", "8");

    ResultatUE ue = s.getResultatsUE().getFirst();
    assertThat(ue.getMoyenne()).isEqualByComparingTo("10.29"); // (12 x 4 + 8 x 3) / 7
    assertThat(ue.isValide()).isTrue();
    assertThat(ue.getCreditsAcquis()).isEqualTo(7);
    assertThat(s.getCreditsAnnuels()).isEqualTo(7);
    assertThat(s.getDettes()).isEmpty();
    assertThat(s.getMoyenne()).isEqualByComparingTo("10.29");
  }

  @Test
  void uneUeNonValideeCapitaliseSesEcValidesEtLesAutresDeviennentDesDettes() {
    SituationAcademique s = situation(inscription(ref.ing1), "12", "5");

    assertThat(s.getResultatsUE().getFirst().isValide()).isFalse(); // (48 + 15) / 7 = 9
    assertThat(s.getCreditsAnnuels()).isEqualTo(4);
    assertThat(s.getDettes()).extracting(d -> d.getEc().getCodeEC(), Dette::getCredits,
        d -> d.getNiveauOrigine().getCode()).containsExactly(tuple("EC-PROG1", 3, "ING1"));
    assertThat(s.getDetteTotale()).isEqualTo(3);
    assertThat(s.versContexte().dettesParNiveau()).containsEntry(ref.ing1.getId(), 3);
  }

  @Test
  void unEcEliminatoireBloqueLUeMalgreUneMoyenneSuffisante() {
    SituationAcademique s = situation(inscription(ref.ing1), "15", "6");

    ResultatUE ue = s.getResultatsUE().getFirst();
    assertThat(ue.getMoyenne()).isEqualByComparingTo("11.14"); // (60 + 18) / 7
    assertThat(ue.isValide()).isFalse();
    assertThat(ue.getResultatsEC()).extracting(ResultatEC::isEliminatoire)
        .containsExactly(false, true);
    assertThat(s.getCreditsAnnuels()).isEqualTo(4);
  }

  @Test
  void uneDetteRepriseEtValideeAugmenteLeCumulSansCompterDansLAnnee() {
    // ETU en ING2 : UE-MAT2 de son niveau, et EC-ALGO1 d'ING1 repris en dette (UE incomplète)
    InscriptionAnnuelle ia = inscription(ref.ing2);
    InscriptionPedagogique ipAna = ip(ia, ana, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.DETTE);
    Dette detteAlgo = new Dette(ref.ecAlgo, 4, ref.ing1, ref.annee);
    Dette detteProg = new Dette(ref.ecProg, 3, ref.ing1, ref.annee);
    AcquisEC acquisAnterieur = new AcquisEC(ia.getEtudiant(), ec("EC-ANC", 900L), ref.annee, 50,
        OrigineAcquis.IMPORT_HISTORIQUE, LocalDate.of(2026, 7, 31), null);

    SituationAcademique s = calcul.calculerSituation(new DossierEtudiant(ia,
        List.of(ipAna, ipAlgo),
        List.of(note(ipAna, "SN", "11"), note(ipAlgo, "CC", "15"), note(ipAlgo, "SN", "15")),
        List.of(acquisAnterieur), List.of(detteAlgo, detteProg), Map.of()), reglages(), true);

    ResultatUE ueInfo = s.getResultatsUE().stream()
        .filter(r -> r.getMaquetteUE() == ref.maquetteInfo).findFirst().orElseThrow();
    assertThat(ueInfo.isComplete()).isFalse();
    assertThat(ueInfo.isValide()).isFalse(); // jamais validée en bloc
    assertThat(s.getCreditsAnnuels()).isEqualTo(5); // EC-ANA2 seulement
    assertThat(s.getCreditsCumules()).isEqualTo(50 + 5 + 4);
    // La dette d'EC-ALGO1 est soldée ; celle d'EC-PROG1, non reprise, reste due
    assertThat(s.getDettes()).singleElement()
        .satisfies(d -> assertThat(d.memeDette(detteProg)).isTrue())
        .isNotSameAs(detteProg); // reportée dans la nouvelle situation
    // La moyenne annuelle ne porte que sur les UE du niveau de l'étudiant
    assertThat(s.getMoyenne()).isEqualByComparingTo("11.00");
  }

  @Test
  void lesCreditsReputesAcquisNeComptentQuAuCumul() {
    InscriptionAnnuelle ia = inscription(ref.ing1);
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipProg = ip(ia, prog, MotifInscriptionEC.NORMAL);

    SituationAcademique s = calcul.calculerSituation(new DossierEtudiant(ia,
        List.of(ipAlgo, ipProg), List.of(note(ipAlgo, "CC", "14"), note(ipAlgo, "SN", "14"),
            note(ipProg, "SN", "12")), List.of(), List.of(), Map.of(),
        new CreditsReputes(60, 60, 0)), reglages(), true);

    assertThat(s.getCreditsAnnuels()).isEqualTo(7);
    assertThat(s.getCreditsCumules()).isEqualTo(127);
    assertThat(s.getCreditsReputes()).isEqualTo(120);
  }

  @Test
  void unEcDejaAcquisNEstCrediteQuUneFois() {
    InscriptionAnnuelle ia = inscription(ref.ing1);
    AcquisEC acquisAlgo = new AcquisEC(ia.getEtudiant(), ref.ecAlgo, ref.annee, 4,
        OrigineAcquis.EQUIVALENCE, LocalDate.of(2026, 7, 31), null);
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipProg = ip(ia, prog, MotifInscriptionEC.NORMAL);

    SituationAcademique s = calcul.calculerSituation(new DossierEtudiant(ia,
        List.of(ipAlgo, ipProg), List.of(note(ipAlgo, "CC", "14"), note(ipAlgo, "SN", "14"),
            note(ipProg, "SN", "12")), List.of(acquisAlgo), List.of(), Map.of()),
        reglages(), true);

    assertThat(s.getCreditsCumules()).isEqualTo(7); // 4 (acquis) + 3, et non 4 + 7
    assertThat(s.getCreditsAnnuels()).isEqualTo(3);
  }

  @Test
  void desNotesManquantesRendentLaSituationIncomplete() {
    InscriptionAnnuelle ia = inscription(ref.ing1);
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipProg = ip(ia, prog, MotifInscriptionEC.NORMAL);

    SituationAcademique s = calcul.calculerSituation(new DossierEtudiant(ia,
        List.of(ipAlgo, ipProg), List.of(note(ipAlgo, "CC", "14"), note(ipProg, "SN", "12")),
        List.of(), List.of(), Map.of()), reglages(), true);

    assertThat(s.estIncomplete()).isTrue();
    assertThat(s.getResultatsUE().getFirst().getMoyenne()).isNull();
    assertThat(s.getMoyenne()).isNull();
  }

  @Test
  void laSituationRetientCeQuElleAuraitEteSansLeRattrapage() {
    // EC-ALGO1 à 12 ; EC-PROG1 à 6 en SN puis 14 au rattrapage
    InscriptionAnnuelle ia = inscription(ref.ing1);
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipProg = ip(ia, prog, MotifInscriptionEC.NORMAL);
    DossierEtudiant dossier = new DossierEtudiant(ia, List.of(ipAlgo, ipProg),
        List.of(note(ipAlgo, "CC", "12"), note(ipAlgo, "SN", "12"), note(ipProg, "SN", "6"),
            note(ipProg, "Rattrapage", "14")), List.of(), List.of(), Map.of());
    SituationAcademique s = calcul.calculerSituation(dossier, reglages(), true);

    calcul.completerSessionNormale(s, dossier, reglages());

    // Avec le rattrapage : UE validée (12,86), 7 crédits ; sans : 9,43, EC-ALGO1 capitalisé
    assertThat(s.getCreditsAnnuels()).isEqualTo(7);
    assertThat(s.getCreditsAnnuelsSessionNormale()).isEqualTo(4);
    ResultatUE ue = s.getResultatsUE().getFirst();
    assertThat(ue.isValide()).isTrue();
    assertThat(ue.getValideSessionNormale()).isFalse();
    assertThat(ue.getPresenteeRattrapage()).isTrue();
  }

  @Test
  void sansNoteDeRattrapageLaSessionNormaleDonneLaMemeSituation() {
    SituationAcademique s = situation(inscription(ref.ing1), "12", "11");
    InscriptionAnnuelle ia = s.getInscriptionAnnuelle();

    calcul.completerSessionNormale(s, new DossierEtudiant(ia, List.of(), List.of(), List.of(),
        List.of(), Map.of()), reglages());

    assertThat(s.getCreditsAnnuelsSessionNormale()).isEqualTo(s.getCreditsAnnuels());
    assertThat(s.getResultatsUE().getFirst().getValideSessionNormale()).isTrue();
    assertThat(s.getResultatsUE().getFirst().getPresenteeRattrapage()).isFalse();
  }

  // --- Données fictives ---

  private SituationAcademique situation(InscriptionAnnuelle ia, String noteAlgo,
      String noteProg) {
    InscriptionPedagogique ipAlgo = ip(ia, algo, MotifInscriptionEC.NORMAL);
    InscriptionPedagogique ipProg = ip(ia, prog, MotifInscriptionEC.NORMAL);
    return calcul.calculerSituation(new DossierEtudiant(ia, List.of(ipAlgo, ipProg),
        List.of(note(ipAlgo, "CC", noteAlgo), note(ipAlgo, "SN", noteAlgo),
            note(ipProg, "SN", noteProg)), List.of(), List.of(), Map.of()), reglages(), true);
  }

  private static Reglages reglages() {
    return reglages(ModeRattrapage.REMPLACE_SN, CombinaisonCC.MOYENNE, TraitementAbsence.ZERO);
  }

  private static Reglages reglages(ModeRattrapage rattrapage, CombinaisonCC cc,
      TraitementAbsence absence) {
    return new Reglages(60, new BigDecimal("10"), new BigDecimal("7"), true, rattrapage,
        ModeMoyenne.PONDEREE_PAR_CREDITS, cc, absence, 15, 3);
  }

  private InscriptionAnnuelle inscription(Niveau niveau) {
    Etudiant etudiant = avecId(new Etudiant("ETU-" + ids.incrementAndGet(), "Test", "Fictif",
        null), ids.incrementAndGet());
    return avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, ref.tc, null, null), StatutInscription.NOUVEAU, null, null),
        ids.incrementAndGet());
  }

  private InscriptionPedagogique ip(InscriptionAnnuelle ia, Enseignement e,
      MotifInscriptionEC motif) {
    return avecId(new InscriptionPedagogique(ia, e, motif, null), ids.incrementAndGet());
  }

  private Note note(InscriptionPedagogique ip, String type, String valeur) {
    return creer(ip, type, new BigDecimal(valeur), StatutNote.PRESENT);
  }

  private Note statut(InscriptionPedagogique ip, String type, StatutNote statut) {
    return creer(ip, type, null, statut);
  }

  private Note creer(InscriptionPedagogique ip, String type, BigDecimal valeur,
      StatutNote statut) {
    TypeEvaluation t = ip.getEnseignement().getTypesEvaluation().stream()
        .filter(x -> x.getLibelle().equals(type)).findFirst().orElseThrow();
    SessionEvaluation session = t.estRattrapage() ? ref.sessionRattrapage : ref.sessionNormale;
    Evaluation evaluation = avecId(new Evaluation(t, session, type + "-" + ids.get(), null),
        ids.incrementAndGet());
    return avecId(new Note(ip, evaluation, valeur, statut, OrigineNote.IMPORT,
        LocalDateTime.of(2027, 1, 25, 10, 0), null), ids.incrementAndGet());
  }

  private static EC ec(String code, Long id) {
    return avecId(new EC(code, "EC " + code), id);
  }

  private MaquetteUE maquetteMat() {
    UE ue = avecId(new UE("UE-MAT2", "Mathématiques 2"), 62L);
    MaquetteUE m = avecId(new MaquetteUE(ue, ref.ing2, ref.s2, true, List.of(ref.tc), List.of(),
        List.of(new DefinitionEnseignement(ec("EC-ANA2", 73L), 5, List.of(
            new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100")))))),
        82L);
    avecId(m.getEnseignements().getFirst(), 97L);
    avecId(m.getEnseignements().getFirst().getTypesEvaluation().getFirst(), 98L);
    return m;
  }
}
