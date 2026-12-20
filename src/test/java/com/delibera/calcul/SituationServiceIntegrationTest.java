package com.delibera.calcul;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.delibera.TestcontainersConfiguration;
import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.OptionRelevement;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.domaine.UEPrioritaire;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.CasCritiquesService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.domaine.Ecole;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lot 4 de M6 de bout en bout sur PostgreSQL (V20) : calcul d'un dossier à délibérer, options et
 * UE prioritaires, enregistrement (version 1), relèvement puis version 2 en vigueur, clé
 * étrangère {@code inscription_pedagogique.dette_id}. Données fictives.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class SituationServiceIntegrationTest {

  private Long deliberationId;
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

  private InscriptionAnnuelle inscription;
  private InscriptionPedagogique ipAlgo;
  private InscriptionPedagogique ipProg;
  private List<Note> notes;
  private ReglePassage regle;

  @BeforeEach
  void preparer() {
    Long ecole = ecoles.save(new Ecole("CAL", "École de calcul fictive", "CAL",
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
    EC algo = persister(new EC("EC-ALGO1", "Algorithmique"));
    EC prog = persister(new EC("EC-PROG1", "Programmation"));
    MaquetteUE maquette = persister(new MaquetteUE(persister(new UE("UE-INF1",
        "Informatique 1")), ing1, s1, true, List.of(tc), List.of(), List.of(
            new DefinitionEnseignement(algo, 4, List.of(sn())),
            new DefinitionEnseignement(prog, 3, List.of(sn())))));
    Etudiant etudiant = persister(new Etudiant("ETU-0001", "Exemple", "Alice", null));
    inscription = persister(new InscriptionAnnuelle(etudiant, annee,
        new Placement(ing1, tc, null, null), StatutInscription.NOUVEAU, null, null));
    ipAlgo = inscrire(maquette.getEnseignements().get(0));
    ipProg = inscrire(maquette.getEnseignements().get(1));
    // EC-PROG1 à 5 : éliminatoire, l'UE n'est pas validée ; EC-ALGO1 capitalisé (4 crédits)
    notes = List.of(noter(ipAlgo, normale, "12"), noter(ipProg, normale, "5"));
    regle = persister(new ReglePassage("ING1-PASSAGE", "Passage ING1", ing1, null, null,
        LocalDate.of(2026, 10, 1), OperateurLogique.ET, List.of(new ConditionRegle(1,
            VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(7),
            true, BigDecimal.valueOf(4), null, null))));
    em.flush();
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void uneSituationADelibererPuisRecalculeeApresRelevementEstVersionnee() {
    // Étant donné la situation calculée : 4 crédits pour 7, seuil limite 4 : à délibérer
    SituationAcademique v1 = calculerEtEnregistrer(dossier(Map.of()));
    em.flush();
    em.clear();

    // Alors la version 1 est en vigueur, avec ses résultats, sa dette et sa proposition
    SituationAcademique lue = situations.enVigueur(deliberationId, inscription.getId())
        .orElseThrow();
    assertThat(lue.getId()).isEqualTo(v1.getId());
    assertThat(lue.getNumeroVersion()).isEqualTo(1);
    assertThat(lue.getDateCalcul()).isNotNull();
    assertThat(lue.getCreditsAnnuels()).isEqualTo(4);
    assertThat(lue.getDetteTotale()).isEqualTo(3);
    assertThat(lue.getMoyenne()).isEqualByComparingTo("9.00");
    assertThat(lue.getResultatsEC()).extracting(r -> r.getEc().getCodeEC(),
        ResultatEC::getNoteEC, ResultatEC::getCreditsAcquis)
        .containsExactly(tuple("EC-ALGO1", new BigDecimal("12.00"), 4),
            tuple("EC-PROG1", new BigDecimal("5.00"), 0));
    assertThat(lue.getDettes()).extracting(d -> d.getEc().getCodeEC(), Dette::getCredits)
        .containsExactly(tuple("EC-PROG1", 3));
    PropositionDecision proposition = lue.getProposition();
    assertThat(proposition.getEtatPropose()).isEqualTo(EtatDecision.A_DELIBERER);
    assertThat(proposition.getExplication())
        .isEqualTo("crédits annuels 4 < 7 ; seuil limite 4 ; règle ING1-PASSAGE version 1");
    assertThat(proposition.conditionDerogee()).isPresent();
    assertThat(proposition.getOptions()).extracting(o -> o.getResultatEC().getEc().getCodeEC(),
        OptionRelevement::getNoteCible, OptionRelevement::getCreditsObtenus,
        OptionRelevement::getRang)
        .containsExactly(tuple("EC-PROG1", new BigDecimal("10.00"), 7, 1));
    assertThat(proposition.getUesPrioritaires()).extracting(
        u -> u.getResultatUE().getMaquetteUE().getUe().getCodeUE(),
        UEPrioritaire::getCreditsApportes, UEPrioritaire::getEcart)
        .containsExactly(tuple("UE-INF1", 3, new BigDecimal("1.00")));

    // Quand le jury relève EC-PROG1 à 10 et que la situation est recalculée
    SituationAcademique v2 = calculerEtEnregistrer(dossier(Map.of(ipProg.getId(),
        new BigDecimal("10"))));
    em.flush();
    em.clear();

    // Alors la version 2 est seule en vigueur, la version 1 reste consultable
    assertThat(situations.versions(deliberationId, inscription.getId()))
        .extracting(SituationAcademique::getNumeroVersion, SituationAcademique::isEnVigueur,
            SituationAcademique::getCreditsAnnuels)
        .containsExactly(tuple(1, false, 4), tuple(2, true, 7));
    assertThat(situations.enVigueur(deliberationId)).singleElement().satisfies(s -> {
      assertThat(s.getId()).isEqualTo(v2.getId());
      assertThat(s.getVersionPrecedente().getId()).isEqualTo(v1.getId());
      assertThat(s.getProposition().getEtatPropose()).isEqualTo(EtatDecision.ADMIS);
      assertThat(s.getDettes()).isEmpty();
      // La note calculée reste celle d'origine, la note relevée la double
      assertThat(s.getResultatsEC()).extracting(ResultatEC::getNoteEC,
          ResultatEC::getNoteRelevee).contains(tuple(new BigDecimal("5.00"),
              new BigDecimal("10.00")));
    });
  }

  @Test
  void uneInscriptionDeMotifDetteNeDesigneQuUneDetteExistante() {
    SituationAcademique v1 = calculerEtEnregistrer(dossier(Map.of()));
    em.flush();
    Long dette = v1.getDettes().getFirst().getId();

    // Une dette existante : acceptée
    assertThat(em.createNativeQuery(
        "update inscription_pedagogique set dette_id = :dette where id = :ip")
        .setParameter("dette", dette).setParameter("ip", ipProg.getId()).executeUpdate())
        .isEqualTo(1);
    // Une dette inconnue : refusée par la clé étrangère (V20)
    assertThatThrownBy(() -> em.createNativeQuery(
        "update inscription_pedagogique set dette_id = :dette where id = :ip")
        .setParameter("dette", dette + 1000).setParameter("ip", ipAlgo.getId()).executeUpdate())
        .hasMessageContaining("fk_inscription_pedagogique_dette");
  }

  @Test
  void unLotNePeutPasContenirDeuxFoisLeMemeEtudiant() {
    SituationCalculee a = calculer(dossier(Map.of()));
    SituationCalculee b = calculer(dossier(Map.of()));

    assertThatThrownBy(() -> situations.enregistrerTout(deliberationId, List.of(a, b)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(situations.enVigueur(deliberationId, inscription.getId())).isEmpty();
  }

  // --- Calcul et enregistrement, comme le fera M7 ---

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

  private DossierEtudiant dossier(Map<Long, BigDecimal> relevees) {
    return new DossierEtudiant(inscription, List.of(ipAlgo, ipProg), notes, List.of(), List.of(),
        relevees);
  }

  // --- Données fictives ---

  private static DefinitionTypeEvaluation sn() {
    return new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100"));
  }

  private InscriptionPedagogique inscrire(Enseignement e) {
    return persister(new InscriptionPedagogique(inscription, e, MotifInscriptionEC.NORMAL, null));
  }

  private Note noter(InscriptionPedagogique ip, SessionEvaluation session, String valeur) {
    Evaluation ev = persister(new Evaluation(ip.getEnseignement().getTypesEvaluation()
        .getFirst(), session, "SN " + ip.getEnseignement().getEc().getCodeEC(), null));
    return persister(new Note(ip, ev, new BigDecimal(valeur), StatutNote.PRESENT,
        OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 25, 10, 0), null));
  }

  private <T> T persister(T entite) {
    em.persist(entite);
    return entite;
  }
}
