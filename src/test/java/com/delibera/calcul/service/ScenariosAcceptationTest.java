package com.delibera.calcul.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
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
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.UE;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * Scénarios d'acceptation T01 à T07 et T10 (SPEC, section 12 ; Project Scope §18), de bout en
 * bout : notes, calcul de la situation (A3, A4), puis proposition (A5). Données fictives : chaque
 * UE contient un seul EC (session normale 100 %, rattrapage).
 */
class ScenariosAcceptationTest {

  private static final Reglages REGLAGES = new Reglages(60, new BigDecimal("10"),
      new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS,
      CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15, 3);

  private final ReferentielFictif ref = new ReferentielFictif();
  private final AtomicLong ids = new AtomicLong(5000L);
  private final CalculServiceImpl calcul = new CalculServiceImpl();
  private final MoteurReglesServiceImpl moteur = new MoteurReglesServiceImpl(calcul);

  @Test
  void t01AuSeuilExactLEtudiantEstAdmis() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ue(3, "12");

    PropositionDecision p = e.proposer(regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(45);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS);
    assertThat(p.getEchecs()).isEmpty();
  }

  @Test
  void t02SousLeSeuilSansSeuilLimiteLEtudiantEstAjourne() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ue(2, "12").ue(1, "6");

    PropositionDecision p = e.proposer(regleAnnuelle(ref.ing1, null));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(44);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.AJOURNE);
    assertThat(p.conditionDerogee()).isEmpty();
  }

  @Test
  void t03AuSeuilLimiteLeDossierEstADeliberer() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ue(3, "8");

    PropositionDecision p = e.proposer(regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(42);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(p.getExplication())
        .isEqualTo("crédits annuels 42 < 45 ; seuil limite 42 ; règle ING1-PASSAGE version 1");
    assertThat(p.conditionDerogee()).get().extracting(ConditionRegle::getVariable)
        .isEqualTo(VariableRegle.CREDITS_ANNUELS);
    // En dessous du seuil limite : ajourné
    Candidat sous = etudiant(ref.ing1).ue(42, "12").ue(2, "8").ue(1, "12");
    assertThat(sous.proposer(regleAnnuelle(ref.ing1, 44)).getEtatPropose())
        .isEqualTo(EtatDecision.AJOURNE);
  }

  @Test
  void t04LeRattrapageQuiFaitAtteindreLeSeuilDonneAdmisApresRattrapage() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ueAvecRattrapage(3, "8", "11");

    PropositionDecision p = e.proposer(regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(45);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS_APRES_RATTRAPAGE);
    assertThat(p.getExplication()).startsWith("conditions satisfaites grâce au rattrapage");
  }

  @Test
  void t05AuSeuilCumuleExactLEtudiantEstAdmis() {
    Candidat e = etudiant(ref.ing2).acquis(60).ue(60, "13");

    PropositionDecision p = e.proposer(regleCumulee(ref.ing2, 118));

    assertThat(e.situation.getCreditsCumules()).isEqualTo(120);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.ADMIS);
  }

  @Test
  void t06UnCumulDe119EstADelibererSeulementAvecUnSeuilLimite() {
    Candidat e = etudiant(ref.ing2).acquis(59).ue(60, "13");

    assertThat(e.situation().getCreditsCumules()).isEqualTo(119);
    assertThat(e.proposer(regleCumulee(ref.ing2, 118)).getEtatPropose())
        .isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(e.proposer(regleCumulee(ref.ing2, null)).getEtatPropose())
        .isEqualTo(EtatDecision.AJOURNE);
  }

  @Test
  void t07UneDetteDuNiveauPrecedentBloqueMalgreLesCredits() {
    Niveau ing4 = avecId(new Niveau("ING4", 4, "Ingénieur 4", false, ref.cycle), 14L);
    Filiere isi = avecId(new Filiere("ISI4", "Systèmes d'information", ref.cycle,
        List.of(ref.ing3, ing4)), 24L);
    Candidat e = new Candidat(ing4, isi).ue(60, "14")
        .detteAnterieure(ec("EC-ING3"), 4, ref.ing3);
    ReglePassage regle = regle(ing4, List.of(
        credits(1, VariableRegle.CREDITS_ANNUELS, 45, 42),
        new ConditionRegle(2, VariableRegle.DETTE_NIVEAU, OperateurComparaison.EGAL,
            BigDecimal.ZERO, false, null, ref.ing3, null)));

    PropositionDecision p = e.proposer(regle);

    assertThat(e.situation.getCreditsAnnuels()).isEqualTo(60);
    assertThat(e.situation.getDetteTotale()).isEqualTo(4);
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.BLOQUE_POUR_DETTE);
    assertThat(p.getExplication()).isEqualTo("dette du niveau ING3 4 != 0 ; "
        + "condition non dérogeable ; règle ING4-PASSAGE version 1");
  }

  @Test
  void t10UnEcAcquisLAnPasseEtValideCetteAnneeNEstCrediteQuUneFois() {
    Candidat e = etudiant(ref.ing1).ue(45, "12");
    EC dejaAcquis = e.pedagogiques.getFirst().getEnseignement().getEc();
    e.acquis.add(new AcquisEC(e.inscription.getEtudiant(), dejaAcquis, ref.annee, 45,
        OrigineAcquis.EQUIVALENCE, LocalDate.of(2026, 7, 31), null));

    assertThat(e.situation().getCreditsCumules()).isEqualTo(45);
    assertThat(e.situation.getCreditsAnnuels()).isZero();
  }

  @Test
  void unDossierIncompletEstSoumisAuJury() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ue(3, null);

    PropositionDecision p = e.proposer(regleAnnuelle(ref.ing1, 42));

    assertThat(e.situation.estIncomplete()).isTrue();
    assertThat(p.getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(p.getExplication()).startsWith("dossier incomplet");
    assertThat(p.conditionDerogee()).isPresent();
  }

  @Test
  void uneConditionNonDerogeableAutreQueLaDetteAjourne() {
    Candidat e = etudiant(ref.ing1).ue(42, "12").ue(3, "8");
    ReglePassage regle = regle(ref.ing1, List.of(new ConditionRegle(1,
        VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(45),
        false, null, null, null)));

    assertThat(e.proposer(regle).getEtatPropose()).isEqualTo(EtatDecision.AJOURNE);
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

  private Candidat etudiant(Niveau niveau) {
    return new Candidat(niveau, ref.tc);
  }

  private EC ec(String code) {
    return avecId(new EC(code, "EC " + code), ids.incrementAndGet());
  }

  /** Dossier d'un étudiant fictif, construit UE par UE. */
  private final class Candidat {
    final InscriptionAnnuelle inscription;
    final List<InscriptionPedagogique> pedagogiques = new ArrayList<>();
    final List<Note> notes = new ArrayList<>();
    final List<AcquisEC> acquis = new ArrayList<>();
    final List<Dette> dettes = new ArrayList<>();
    SituationAcademique situation;

    Candidat(Niveau niveau, Filiere filiere) {
      Etudiant etudiant = avecId(new Etudiant(
          "ETU-" + ids.incrementAndGet(), "Test", "Fictif", null), ids.incrementAndGet());
      inscription = avecId(new InscriptionAnnuelle(etudiant, ref.annee,
          new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null, null),
          ids.incrementAndGet());
    }

    /** UE d'un EC de {@code credits} crédits ; {@code note} nulle : note manquante. */
    Candidat ue(int credits, String note) {
      return ueAvecRattrapage(credits, note, null);
    }

    Candidat ueAvecRattrapage(int credits, String sn, String rat) {
      Enseignement e = enseignement(credits);
      InscriptionPedagogique ip = avecId(new InscriptionPedagogique(inscription, e,
          MotifInscriptionEC.NORMAL, null), ids.incrementAndGet());
      pedagogiques.add(ip);
      if (sn != null) {
        notes.add(note(ip, e.getTypesEvaluation().get(0), sn));
      }
      if (rat != null) {
        notes.add(note(ip, e.getTypesEvaluation().get(1), rat));
      }
      return this;
    }

    Candidat acquis(int credits) {
      acquis.add(new AcquisEC(inscription.getEtudiant(), ec("EC-ACQ" + credits), ref.annee,
          credits, OrigineAcquis.IMPORT_HISTORIQUE, LocalDate.of(2026, 7, 31), null));
      return this;
    }

    Candidat detteAnterieure(EC ec, int credits, Niveau niveau) {
      dettes.add(new Dette(ec, credits, niveau, ref.annee));
      return this;
    }

    SituationAcademique situation() {
      situation = calcul.calculerSituation(dossier(), REGLAGES, true);
      return situation;
    }

    PropositionDecision proposer(ReglePassage regle) {
      return moteur.proposer(situation(), regle, dossier(), REGLAGES);
    }

    private DossierEtudiant dossier() {
      return new DossierEtudiant(inscription, pedagogiques, notes, acquis, dettes, Map.of());
    }

    private Enseignement enseignement(int credits) {
      long n = ids.incrementAndGet();
      UE ue = avecId(new UE("UE-" + n, "UE fictive " + n), n);
      MaquetteUE m = avecId(new MaquetteUE(ue, inscription.getNiveau(), ref.s1, true,
          List.of(inscription.getFiliere()), List.of(), List.of(new DefinitionEnseignement(
              ec("EC-" + n), credits, List.of(
                  new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100")),
                  new DefinitionTypeEvaluation(NatureEvaluation.RAT, "Rattrapage",
                      new BigDecimal("100")))))), ids.incrementAndGet());
      Enseignement e = avecId(m.getEnseignements().getFirst(), ids.incrementAndGet());
      e.getTypesEvaluation().forEach(t -> avecId(t, ids.incrementAndGet()));
      return e;
    }

    private Note note(InscriptionPedagogique ip, TypeEvaluation t, String valeur) {
      Evaluation ev = avecId(new Evaluation(t, t.estRattrapage() ? ref.sessionRattrapage
          : ref.sessionNormale, t.getLibelle(), null), ids.incrementAndGet());
      return avecId(new Note(ip, ev, new BigDecimal(valeur), StatutNote.PRESENT,
          OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 25, 10, 0), null),
          ids.incrementAndGet());
    }
  }
}
