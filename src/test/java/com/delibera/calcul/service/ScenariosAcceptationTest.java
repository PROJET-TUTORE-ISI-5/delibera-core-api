package com.delibera.calcul.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Scénarios d'acceptation T01 à T07 et T10 (SPEC, section 12 ; Project Scope §18), de bout en
 * bout : notes, calcul de la situation (A3, A4), puis proposition (A5), sur des dossiers
 * fictifs ({@link DossierFictif}).
 */
class ScenariosAcceptationTest {

  private static final Reglages REGLAGES = new Reglages(60, new BigDecimal("10"),
      new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS,
      CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15, 3);

  private final ReferentielFictif ref = new ReferentielFictif();
  private final CalculServiceImpl calcul = new CalculServiceImpl();
  private final MoteurReglesServiceImpl moteur = new MoteurReglesServiceImpl(calcul);

  @Test
  void t01AuSeuilExactLEtudiantEstAdmis() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ue(3, "12");

    PropositionDecision p = proposer(e, regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(45);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS);
    assertThat(p.getEchecs()).isEmpty();
  }

  @Test
  void t02SousLeSeuilSansSeuilLimiteLEtudiantEstAjourne() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ue(2, "12").ue(1, "6");

    PropositionDecision p = proposer(e, regleAnnuelle(ref.ing1, null));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(44);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.AJOURNE);
    assertThat(p.conditionDerogee()).isEmpty();
  }

  @Test
  void t03AuSeuilLimiteLeDossierEstADeliberer() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ue(3, "8");

    PropositionDecision p = proposer(e, regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(42);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(p.getExplication())
        .isEqualTo("crédits annuels 42 < 45 ; seuil limite 42 ; règle ING1-PASSAGE version 1");
    assertThat(p.conditionDerogee()).get().extracting(ConditionRegle::getVariable)
        .isEqualTo(VariableRegle.CREDITS_ANNUELS);
    // En dessous du seuil limite : ajourné
    DossierFictif sous = etudiant(ref.ing1).ue(42, "12").ue(2, "8").ue(1, "12");
    assertThat(proposer(sous, regleAnnuelle(ref.ing1, 44)).getEtatPropose())
        .isEqualTo(EtatDecision.AJOURNE);
  }

  @Test
  void t04LeRattrapageQuiFaitAtteindreLeSeuilDonneAdmisApresRattrapage() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ueAvecRattrapage(3, "8", "11");

    PropositionDecision p = proposer(e, regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(45);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS_APRES_RATTRAPAGE);
    assertThat(p.getExplication()).startsWith("conditions satisfaites grâce au rattrapage");
  }

  @Test
  void t05AuSeuilCumuleExactLEtudiantEstAdmis() {
    DossierFictif e = etudiant(ref.ing2).acquis(60).ue(60, "13");

    PropositionDecision p = proposer(e, regleCumulee(ref.ing2, 118));

    assertThat(e.situation.getCreditsCumules()).isEqualTo(120);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS);
  }

  @Test
  void t06UnCumulDe119EstADelibererSeulementAvecUnSeuilLimite() {
    DossierFictif e = etudiant(ref.ing2).acquis(59).ue(60, "13");

    assertThat(situation(e).getCreditsCumules()).isEqualTo(119);
    assertThat(proposer(e, regleCumulee(ref.ing2, 118)).getEtatPropose())
        .isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(proposer(e, regleCumulee(ref.ing2, null)).getEtatPropose())
        .isEqualTo(EtatDecision.AJOURNE);
  }

  @Test
  void unCumulDe117AvecUneConditionEgaleEtUnSeuilLimiteEstADeliberer() {
    // « crédits cumulés = 120 (dér. 115) » : la marge suit le seuil limite (décision 0043)
    DossierFictif e = etudiant(ref.ing2).acquis(60).ue(57, "13");
    ReglePassage egal = regle(ref.ing2, List.of(new ConditionRegle(1,
        VariableRegle.CREDITS_CUMULES, OperateurComparaison.EGAL, BigDecimal.valueOf(120), true,
        BigDecimal.valueOf(115), null, null)));

    assertThat(situation(e).getCreditsCumules()).isEqualTo(117);
    assertThat(proposer(e, egal).getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
  }

  @Test
  void t07UneDetteDuNiveauPrecedentBloqueMalgreLesCredits() {
    Niveau ing4 = avecId(new Niveau("ING4", 4, "Ingénieur 4", false, ref.cycle), 14L);
    Filiere isi = avecId(new Filiere("ISI4", "Systèmes d'information", ref.cycle,
        List.of(ref.ing3, ing4)), 24L);
    DossierFictif e = new DossierFictif(ref, ing4, isi).ue(60, "14")
        .detteAnterieure(DossierFictif.ec("EC-ING3"), 4, ref.ing3);
    ReglePassage regle = regle(ing4, List.of(
        credits(1, VariableRegle.CREDITS_ANNUELS, 45, 42),
        new ConditionRegle(2, VariableRegle.DETTE_NIVEAU, OperateurComparaison.EGAL,
            BigDecimal.ZERO, false, null, ref.ing3, null)));

    PropositionDecision p = proposer(e, regle);

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(60);
    assertThat(e.situation.getDetteTotale()).isEqualTo(4);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.BLOQUE_POUR_DETTE);
    assertThat(p.getExplication()).isEqualTo("dette du niveau ING3 4 != 0 ; "
        + "condition non dérogeable ; règle ING4-PASSAGE version 1");
  }

  @Test
  void t10UnEcAcquisLAnPasseEtValideCetteAnneeNEstCrediteQuUneFois() {
    DossierFictif e = etudiant(ref.ing1).ue(45, "12");
    EC dejaAcquis = e.pedagogiques.getFirst().getEnseignement().getEc();
    e.acquis.add(new AcquisEC(e.inscription.getEtudiant(), dejaAcquis, ref.annee, 45,
        OrigineAcquis.EQUIVALENCE, LocalDate.of(2026, 7, 31), null));

    assertThat(situation(e).getCreditsCumules()).isEqualTo(45);
    assertThat(e.situation.getCreditsAnnuels()).isZero();
  }

  @Test
  void unDossierIncompletEstSoumisAuJury() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ue(3, null);

    PropositionDecision p = proposer(e, regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.estIncomplete()).isTrue();
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(p.getExplication()).startsWith("dossier incomplet");
    assertThat(p.conditionDerogee()).isPresent();
  }

  @Test
  void uneConditionNonDerogeableAutreQueLaDetteAjourne() {
    DossierFictif e = etudiant(ref.ing1).ue(42, "12").ue(3, "8");
    ReglePassage regle = regle(ref.ing1, List.of(new ConditionRegle(1,
        VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(45),
        false, null, null, null)));

    assertThat(proposer(e, regle).getEtatPropose()).isEqualTo(EtatDecision.AJOURNE);
  }

  // --- Règles fictives ---

  private ReglePassage regleAnnuelle(Niveau niveau, Integer seuilLimite) {
    return regle(niveau, List.of(credits(1, VariableRegle.CREDITS_ANNUELS, 45,
        seuilLimite)));
  }

  private ReglePassage regleCumulee(Niveau niveau, Integer seuilLimite) {
    return regle(niveau, List.of(credits(1, VariableRegle.CREDITS_CUMULES, 120,
        seuilLimite)));
  }

  private static ConditionRegle credits(int ordre, VariableRegle variable, int valeur,
      Integer seuilLimite) {
    return new ConditionRegle(ordre, variable, OperateurComparaison.SUP_EGAL,
        BigDecimal.valueOf(valeur), true,
        seuilLimite == null ? null : BigDecimal.valueOf(seuilLimite), null, null);
  }

  private static ReglePassage regle(Niveau niveau, List<ConditionRegle> conditions) {
    return new ReglePassage(niveau.getCode() + "-PASSAGE", "Passage " + niveau.getCode(),
        niveau, null, null, LocalDate.of(2026, 10, 1), OperateurLogique.ET, conditions);
  }

  // --- Étudiants fictifs ---

  private DossierFictif etudiant(Niveau niveau) {
    return new DossierFictif(ref, niveau, ref.tc);
  }

  private SituationAcademique situation(DossierFictif e) {
    e.situation = calcul.calculerSituation(e.dossier(), REGLAGES, true);
    return e.situation;
  }

  private PropositionDecision proposer(DossierFictif e, ReglePassage regle) {
    return moteur.proposer(situation(e), regle, e.dossier(), REGLAGES);
  }
}
