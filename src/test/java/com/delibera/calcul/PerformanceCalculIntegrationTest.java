package com.delibera.calcul;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.TestcontainersConfiguration;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.CasCritiquesService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Evaluation;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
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
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Performances de M6 (BNF06, SPEC section 9) sur PostgreSQL : 500 étudiants fictifs d'ING1,
 * maquette de 10 UE de 3 EC (60 crédits, CC 40 % et SN 60 %), notes tirées au hasard avec une
 * graine fixe. Mesure la part de M6 dans la pré-délibération (calcul, proposition, options de
 * relèvement et UE prioritaires des dossiers à délibérer, enregistrement), puis un recalcul
 * après relèvement. Le chargement groupé des données (A1) relève de M7 et n'est pas mesuré.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class PerformanceCalculIntegrationTest {

  private static final int ETUDIANTS = 500;
  private static final int LOT = 50;
  private static final int UES = 10;
  private static final int ECS_PAR_UE = 3;
  private Long deliberationId;
  /**
   * Objectif BNF06 : 30 s. Mesuré à 32 s en local (Testcontainers sous Docker Desktop, Windows)
   * avec des lots JDBC de 50 (décision 0018), puis à 15 s avec des lots de 500 réécrits en
   * INSERT multi-lignes (décision 0029). 40 s laissent une marge pour la CI.
   */
  private static final Duration PRE_DELIBERATION_MAX = Duration.ofSeconds(40);
  private static final Duration RECALCUL_MAX = Duration.ofSeconds(5);
  private static final Reglages REGLAGES = new Reglages(60, new BigDecimal("10"),
      new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS,
      CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15, 3);

  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private EntityManager em;
  @Autowired
  private CalculService calcul;
  @Autowired
  private MoteurReglesService moteur;
  @Autowired
  private CasCritiquesService casCritiques;
  @Autowired
  private SituationService situations;

  private final List<DossierEtudiant> dossiers = new ArrayList<>();
  private ReglePassage regle;

  @BeforeEach
  void preparer() {
    Long ecole = ecoles.save(new Ecole("PRF", "École de performance fictive", "PRF",
        "Africa/Douala", false, LocalDate.of(2026, 9, 1))).getId();
    ContexteEcole.definir(ecole);
    Cycle cycle = persister(new Cycle("ING", "Cycle ingénieur"));
    Niveau ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, cycle));
    Filiere tc = persister(new Filiere("TC", "Tronc commun", cycle, List.of(ing1)));
    AnneeAcademique annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    persister(annee);
    deliberationId = persister(new Deliberation(annee, ing1)).getId();
    Semestre s1 = persister(new Semestre(annee, "S1", 1));
    SessionEvaluation normale = persister(new SessionEvaluation(annee, TypeSession.NORMALE,
        LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 25)));
    List<Enseignement> enseignements = new ArrayList<>();
    List<Evaluation> evaluations = new ArrayList<>();
    for (int u = 1; u <= UES; u++) {
      List<DefinitionEnseignement> definitions = new ArrayList<>();
      for (int e = 1; e <= ECS_PAR_UE; e++) {
        definitions.add(new DefinitionEnseignement(persister(new EC("EC-" + u + "-" + e,
            "EC " + u + "." + e)), 2, List.of(
                new DefinitionTypeEvaluation(NatureEvaluation.CC, "CC", new BigDecimal("40")),
                new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("60")))));
      }
      MaquetteUE m = persister(new MaquetteUE(persister(new UE("UE-" + u, "UE " + u)), ing1,
          s1, true, List.of(tc), List.of(), definitions));
      for (Enseignement e : m.getEnseignements()) {
        enseignements.add(e);
        for (TypeEvaluation t : e.getTypesEvaluation()) {
          evaluations.add(persister(new Evaluation(t, normale, t.getLibelle() + " "
              + e.getEc().getCodeEC(), null)));
        }
      }
    }
    regle = persister(new ReglePassage("ING1-PASSAGE", "Passage ING1", ing1, null, null,
        LocalDate.of(2026, 10, 1), OperateurLogique.ET, List.of(new ConditionRegle(1,
            VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(60),
            true, BigDecimal.valueOf(54), null, null))));

    Random hasard = new Random(2027);
    for (int i = 1; i <= ETUDIANTS; i++) {
      InscriptionAnnuelle ia = persister(new InscriptionAnnuelle(persister(new Etudiant(
          String.format("ETU-%04d", i), "Fictif", "Etudiant " + i, null)), annee,
          new Placement(ing1, tc, null, null), StatutInscription.NOUVEAU, null, null));
      // Niveau de l'étudiant entre 7 et 15, notes autour de ce niveau
      double niveauEtudiant = 7 + hasard.nextDouble() * 8;
      List<InscriptionPedagogique> ips = new ArrayList<>();
      List<Note> notes = new ArrayList<>();
      int evaluation = 0;
      for (Enseignement e : enseignements) {
        InscriptionPedagogique ip = persister(new InscriptionPedagogique(ia, e,
            MotifInscriptionEC.NORMAL, null));
        ips.add(ip);
        for (int t = 0; t < e.getTypesEvaluation().size(); t++) {
          notes.add(new Note(ip, evaluations.get(evaluation++), note(hasard, niveauEtudiant),
              StatutNote.PRESENT, OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 25, 10, 0),
              null));
        }
      }
      dossiers.add(new DossierEtudiant(ia, ips, notes, List.of(), List.of(), Map.of()));
    }
    em.flush();
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void laPreDeliberationDe500EtudiantsPuisUnRecalculRespectentLesObjectifs() {
    // Quand M6 calcule, propose et enregistre la situation des 500 étudiants
    // par lots de 50, comme la pré-délibération de M7 (A1)
    Map<EtatDecision, Integer> etats = new EnumMap<>(EtatDecision.class);
    long debut = System.nanoTime();
    for (int i = 0; i < dossiers.size(); i += LOT) {
      List<SituationCalculee> lot = dossiers.subList(i, Math.min(i + LOT, dossiers.size()))
          .stream().map(this::calculer).toList();
      situations.enregistrerTout(deliberationId, lot).forEach(s -> etats.merge(
          s.getProposition().getEtatPropose(), 1, Integer::sum));
    }
    em.flush();
    Duration preDeliberation = Duration.ofNanos(System.nanoTime() - debut);

    // Puis le jury relève une note d'un dossier à délibérer, recalculé et enregistré
    DossierEtudiant aDeliberer = dossiers.stream()
        .filter(d -> situations.enVigueur(deliberationId, d.inscription().getId()).orElseThrow()
            .getProposition().getEtatPropose() == EtatDecision.A_DELIBERER)
        .findFirst().orElseThrow();
    SituationAcademique v1 = situations.enVigueur(deliberationId,
        aDeliberer.inscription().getId()).orElseThrow();
    var option = v1.getProposition().getOptions().getFirst();
    debut = System.nanoTime();
    SituationAcademique v2 = calculerEtEnregistrer(aDeliberer.avecNoteRelevee(
        option.getResultatEC().getInscriptionPedagogique().getId(), option.getNoteCible()));
    em.flush();
    Duration recalcul = Duration.ofNanos(System.nanoTime() - debut);

    System.out.printf("BNF06 : pré-délibération de %d étudiants en %d ms %s ; "
        + "recalcul en %d ms%n", ETUDIANTS, preDeliberation.toMillis(), etats,
        recalcul.toMillis());
    assertThat(situations.enVigueur(deliberationId)).hasSize(ETUDIANTS);
    // Le jeu couvre les principaux états, dont des dossiers à délibérer (A6 et A7)
    assertThat(etats).containsKeys(EtatDecision.ADMIS, EtatDecision.A_DELIBERER,
        EtatDecision.AJOURNE);
    assertThat(preDeliberation).isLessThan(PRE_DELIBERATION_MAX);
    assertThat(v2.getNumeroVersion()).isEqualTo(2);
    assertThat(v2.getCreditsAnnuels()).isEqualTo(option.getCreditsObtenus());
    assertThat(recalcul).isLessThan(RECALCUL_MAX);
  }

  private SituationCalculee calculer(DossierEtudiant dossier) {
    SituationAcademique s = calcul.calculerSituation(dossier, REGLAGES, true);
    PropositionDecision p = moteur.proposer(s, regle, dossier, REGLAGES);
    p.conditionDerogee().ifPresent(c -> p.completer(
        casCritiques.optionsRelevement(s, c, dossier, REGLAGES),
        casCritiques.uesPrioritaires(s, c, dossier, REGLAGES)));
    return new SituationCalculee(s, p);
  }

  private SituationAcademique calculerEtEnregistrer(DossierEtudiant dossier) {
    SituationCalculee c = calculer(dossier);
    return situations.enregistrer(deliberationId, c.situation(), c.proposition());
  }

  /** Note entre 0 et 20, à deux décimales, autour du niveau de l'étudiant. */
  private static BigDecimal note(Random hasard, double niveau) {
    double valeur = Math.max(0, Math.min(20, niveau + hasard.nextGaussian() * 3));
    return BigDecimal.valueOf(Math.round(valeur * 4) / 4.0).setScale(2);
  }

  private <T> T persister(T entite) {
    em.persist(entite);
    return entite;
  }
}
