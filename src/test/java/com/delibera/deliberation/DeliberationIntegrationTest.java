package com.delibera.deliberation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.Dette;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.calcul.domaine.SituationAcademique;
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
import com.delibera.notification.domaine.Courriel;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.repository.CourrielRepository;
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
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.PermissionRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lot 1 de M7 de bout en bout sur PostgreSQL (V21) : création d'une délibération, pré-délibération
 * (A1) avec versions figées des paramètres et des règles (T09), consultation des situations.
 * Données fictives.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class DeliberationIntegrationTest {

  private static final Reglages REGLAGES = new Reglages(7, new BigDecimal("10"),
      new BigDecimal("7"), true, ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS,
      CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 15, 3);

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EntityManager em;
  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private PermissionRepository permissions;
  @Autowired
  private RoleRepository roles;
  @Autowired
  private UtilisateurRepository utilisateurs;
  @Autowired
  private SessionUtilisateurRepository sessions;
  @Autowired
  private SituationService situations;
  @Autowired
  private JournalAuditRepository journal;
  @Autowired
  private com.delibera.documents.config.DocumentsProprietes documents;
  @Autowired
  private CourrielRepository courriels;

  private final JsonMapper json = JsonMapper.builder().build();

  private Long ecole;
  private AnneeAcademique annee;
  private Niveau ing1;
  private ReglePassage regle;
  private SessionUtilisateur gestionnaire;
  private SessionUtilisateur consultant;

  @BeforeEach
  void preparer() {
    ecole = ecoles.save(new Ecole("DLB", "École de délibération fictive", "DLB",
        "Africa/Douala", false, LocalDate.of(2026, 9, 1))).getId();
    ContexteEcole.definir(ecole);
    Cycle cycle = persister(new Cycle("ING", "Cycle ingénieur"));
    ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, cycle));
    Filiere tc = persister(new Filiere("TC", "Tronc commun", cycle, List.of(ing1)));
    Filiere gi = persister(new Filiere("GI", "Génie industriel", cycle, List.of(ing1)));
    annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    persister(annee);
    Semestre s1 = persister(new Semestre(annee, "S1", 1));
    SessionEvaluation normale = persister(new SessionEvaluation(annee, TypeSession.NORMALE,
        LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 25)));
    persister(new SessionEvaluation(annee, TypeSession.RATTRAPAGE, LocalDate.of(2027, 6, 1),
        LocalDate.of(2027, 6, 15)));
    EC algo = persister(new EC("EC-ALGO1", "Algorithmique"));
    EC prog = persister(new EC("EC-PROG1", "Programmation"));
    MaquetteUE maquette = persister(new MaquetteUE(persister(new UE("UE-INF1",
        "Informatique 1")), ing1, s1, true, List.of(tc), List.of(), List.of(
            new DefinitionEnseignement(algo, 4, List.of(sn(), rat())),
            new DefinitionEnseignement(prog, 3, List.of(sn(), rat())))));
    // Alice valide tout (7 crédits) ; Bruno n'a que EC-ALGO1 (4 crédits, seuil limite 4) ;
    // Chloé est en GI, filière qu'aucune règle ne couvre
    inscrire("ETU-0001", "Alice", tc, maquette, normale, "12", "11");
    inscrire("ETU-0002", "Bruno", tc, maquette, normale, "12", "5");
    inscrire("ETU-0003", "Chloé", gi, null, normale);
    ParametreDeliberation parametres = new ParametreDeliberation(annee, PorteeParametres.ECOLE,
        null, null, REGLAGES);
    parametres.activer(LocalDateTime.of(2026, 10, 1, 8, 0));
    persister(parametres);
    regle = new ReglePassage("ING1-TC", "Passage ING1 tronc commun", ing1, tc, null,
        LocalDate.of(2026, 10, 1), OperateurLogique.ET, List.of(new ConditionRegle(1,
            VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(7),
            true, BigDecimal.valueOf(4), null, null)));
    regle.activer(LocalDateTime.of(2026, 10, 1, 8, 0));
    persister(regle);
    gestionnaire = session(avecRole("gestion@dlb.test", "PREDELIB_LANCER",
        "DOSSIER_CONSULTER", "RATTRAPAGE_SAISIR"));
    consultant = session(avecRole("consult@dlb.test", "DOSSIER_CONSULTER"));
    em.flush();
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void uneSeuleDeliberationParAnneeEtNiveauCreeeParLeGestionnaire() throws Exception {
    creer(consultant).andExpect(status().isForbidden());
    creer(gestionnaire)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.statut").value("EN_PREPARATION"))
        .andExpect(jsonPath("$.niveauCode").value("ING1"))
        .andExpect(jsonPath("$.parametres").isEmpty());
    creer(gestionnaire)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DELIBERATION_EXISTANTE"));
    mockMvc.perform(get("/api/v1/deliberations").with(jeton(consultant))
            .param("anneeId", annee.getId().toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)));
  }

  @Test
  void leGestionnaireSaisitLeRattrapageEtTraiteLesNotesSignalees() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    String rattrapage = "/api/v1/deliberations/" + id + "/rattrapage";

    // Avant la pré-délibération : rien n'est attendu
    mockMvc.perform(get(rattrapage).with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.calculDisponible").value(false))
        .andExpect(jsonPath("$.modifiable").value(true))
        .andExpect(jsonPath("$.lignes", hasSize(0)));
    lancer(id, gestionnaire).andExpect(status().isOk());

    // Bruno n'a pas EC-PROG1 (5) ; EC-ALGO1 est capitalisé : une seule note attendue
    mockMvc.perform(get(rattrapage).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.calculDisponible").value(true))
        .andExpect(jsonPath("$.modifiable").value(false))
        .andExpect(jsonPath("$.lignes[*].matricule", contains("ETU-0002")))
        .andExpect(jsonPath("$.lignes[0].codeEC").value("EC-PROG1"))
        .andExpect(jsonPath("$.lignes[0].noteSessionNormale").value(5.0))
        .andExpect(jsonPath("$.lignes[0].etat").value("A_SAISIR"));
    SessionUtilisateur intrus = session(sansRole("intrus@dlb.test", "Ivan"));
    mockMvc.perform(get(rattrapage).with(jeton(intrus))).andExpect(status().isForbidden());

    // Quand le gestionnaire saisit Bruno, et Alice sur un EC qu'elle a déjà
    Long brunoProg = inscriptionPedagogique("ETU-0002", "EC-PROG1");
    Long aliceAlgo = inscriptionPedagogique("ETU-0001", "EC-ALGO1");
    saisirRattrapage(id, consultant, noteRat(brunoProg, "11.5"))
        .andExpect(status().isForbidden());
    saisirRattrapage(id, gestionnaire, noteRat(brunoProg, "21"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("NOTE_INVALIDE"));
    JsonNode vue = lireJson(saisirRattrapage(id, gestionnaire,
            noteRat(brunoProg, "11.5") + "," + noteRat(aliceAlgo, "14"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.notesApresCalcul").value(2))
        .andExpect(jsonPath("$.lignes[*].etat", contains("SIGNALEE", "SAISIE"))));
    Long noteAlice = vue.get("lignes").get(0).get("noteId").asLong();
    Long noteBruno = vue.get("lignes").get(1).get("noteId").asLong();

    // Alors la note d'Alice est signalée : confirmée, puis exclue ; celle de Bruno ne l'est pas
    mockMvc.perform(post(rattrapage + "/notes/" + noteBruno + "/confirmation")
            .with(jeton(gestionnaire)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("NOTE_NON_SIGNALEE"));
    mockMvc.perform(post(rattrapage + "/notes/" + noteAlice + "/confirmation")
            .with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lignes[0].etat").value("CONFIRMEE"));
    mockMvc.perform(post(rattrapage + "/notes/" + noteAlice + "/exclusion")
            .with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.lignes[*].matricule", contains("ETU-0002")));
    assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "Note", noteAlice, "NOTE_RAT_"))
        .extracting(JournalAudit::getAction)
        .containsExactly("NOTE_RAT_EXCLUE", "NOTE_RAT_CONFIRMEE");

    // La pré-délibération relancée retient la note de rattrapage de Bruno
    lancer(id, gestionnaire).andExpect(status().isOk());
    assertThat(situation(id, "ETU-0002").get("etatPropose").asText())
        .isEqualTo("ADMIS_APRES_RATTRAPAGE");
  }

  @Test
  void lesNotesSignaleesBloquentLOuvertureDeLaSeance() throws Exception {
    // Étant donné une délibération pré-délibérée, son jury, et une note signalée pour Alice
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    SessionUtilisateur president = session(sansRole("president@dlb.test", "Paule"));
    SessionUtilisateur membre = session(sansRole("membre@dlb.test", "Marc"));
    SessionUtilisateur administrateur = session(avecRole("admin@dlb.test", "JURY_CONSTITUER"));
    constituer(id, administrateur, idDe(president), idDe(membre)).andExpect(status().isOk());
    JsonNode vue = lireJson(saisirRattrapage(id, gestionnaire,
            noteRat(inscriptionPedagogique("ETU-0001", "EC-ALGO1"), "14"))
        .andExpect(status().isOk()));
    Long noteAlice = vue.get("lignes").get(0).get("noteId").asLong();
    String controles = "/api/v1/deliberations/" + id + "/controles";

    // Alors l'écran la signale, et la séance ne s'ouvre pas
    mockMvc.perform(get(controles).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etape").value("OUVERTURE_SEANCE"))
        .andExpect(jsonPath("$.pret").value(false))
        .andExpect(jsonPath("$.controles[?(@.code == 'NOTES_SIGNALEES')].nombre").value(1))
        .andExpect(jsonPath("$.controles[?(@.code == 'JURY_NON_CONSTITUE')].satisfait")
            .value(true));
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("NOTES_SIGNALEES"));

    // Quand la note est exclue, la séance s'ouvre
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/rattrapage/notes/" + noteAlice
            + "/exclusion").with(jeton(gestionnaire)))
        .andExpect(status().isOk());
    mockMvc.perform(get(controles).with(jeton(consultant)))
        .andExpect(jsonPath("$.pret").value(true));
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isOk());
  }

  @Test
  void laClotureEtLaPublicationSuiventLesControles() throws Exception {
    // Étant donné une séance où le président ajourne Bruno
    reglePour("GI");
    Seance seance = seanceOuverte();
    String controles = "/api/v1/deliberations/" + seance.id() + "/controles";
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.president(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());

    // Quand le compte du membre est désactivé : la clôture est bloquée
    Utilisateur membre = utilisateurs.findById(idDe(seance.membre())).orElseThrow();
    membre.desactiver();
    utilisateurs.saveAndFlush(membre);
    mockMvc.perform(get(controles).with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etape").value("CLOTURE"))
        .andExpect(jsonPath("$.pret").value(false))
        .andExpect(jsonPath("$.controles[0].gravite").value("BLOQUANT"))
        .andExpect(jsonPath("$.controles[?(@.code == 'JURY_INACTIF')].nombre").value(1))
        .andExpect(jsonPath("$.controles[?(@.code == 'DOSSIERS_EN_ATTENTE')].satisfait")
            .value(true))
        .andExpect(jsonPath("$.controles[?(@.code == 'RELEVEMENTS_NOMBREUX')].gravite")
            .value("AVERTISSEMENT"));
    valider(seance.id(), seance.president())
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("JURY_INACTIF"));

    // Le membre remplacé, la clôture passe ; la publication attend le PV signé
    SessionUtilisateur remplacant = session(sansRole("remplacant@dlb.test", "Rita"));
    constituer(seance.id(), seance.administrateur(), idDe(seance.president()),
            idDe(remplacant))
        .andExpect(status().isOk());
    valider(seance.id(), seance.president()).andExpect(status().isOk());
    mockMvc.perform(get(controles).with(jeton(seance.president())))
        .andExpect(jsonPath("$.etape").value("PUBLICATION"))
        .andExpect(jsonPath("$.controles[0].code").value("PV_NON_SIGNE"))
        .andExpect(jsonPath("$.controles[0].satisfait").value(false));
    publier(seance.id(), seance.president())
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("PV_NON_SIGNE"));
    pvSigne(seance);
    mockMvc.perform(get(controles).with(jeton(seance.president())))
        .andExpect(jsonPath("$.pret").value(true));
    publier(seance.id(), seance.president()).andExpect(status().isOk());
    mockMvc.perform(get(controles).with(jeton(seance.president())))
        .andExpect(jsonPath("$.etape").doesNotExist())
        .andExpect(jsonPath("$.controles", hasSize(0)));
  }

  @Test
  void laSimulationReevalueLesPropositionsSansRienEnregistrer() throws Exception {
    // Étant donné une séance ouverte : la règle figée et les propositions actuelles
    Seance seance = seanceOuverte();
    String simulation = "/api/v1/deliberations/" + seance.id() + "/simulation";
    JsonNode actuelle = lireJson(mockMvc.perform(get(simulation).with(jeton(seance.membre())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.regles[0].conditions[0].variable").value("CREDITS_ANNUELS"))
        .andExpect(jsonPath("$.changements", hasSize(0))));
    long condition = actuelle.get("regles").get(0).get("conditions").get(0).get("id").asLong();
    String alice = situation(seance.id(), "ETU-0001").get("etatPropose").asText();

    // Quand le jury simule un seuil inatteignable, sans marge
    mockMvc.perform(post(simulation).with(jeton(seance.membre()))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"seuils\":[{\"conditionId\":" + condition + ",\"valeur\":1000}]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.apres.ADMIS").doesNotExist())
        .andExpect(jsonPath("$.changements[?(@.matricule == 'ETU-0001')].apres")
            .value("AJOURNE"))
        .andExpect(jsonPath("$.changements[?(@.matricule == 'ETU-0001')].avant").value(alice));

    // Alors rien n'est enregistré ; un seuil incohérent ou étranger est refusé
    assertThat(situation(seance.id(), "ETU-0001").get("etatPropose").asText()).isEqualTo(alice);
    mockMvc.perform(post(simulation).with(jeton(seance.membre()))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"seuils\":[{\"conditionId\":" + condition
                + ",\"valeur\":10,\"seuilLimite\":12}]}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("SEUIL_LIMITE_INVALIDE"));
    mockMvc.perform(post(simulation).with(jeton(seance.membre()))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"seuils\":[{\"conditionId\":999999,\"valeur\":10}]}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CONDITION_INCONNUE"));
    SessionUtilisateur intrus = session(sansRole("intrus@dlb.test", "Ivan"));
    mockMvc.perform(get(simulation).with(jeton(intrus))).andExpect(status().isForbidden());
  }

  @Test
  void laSimulationAttendLaSeance() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/simulation").with(jeton(consultant)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
  }

  @Test
  void laSyntheseCompareALaDeliberationClotureeDeLAnneePrecedente() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    String synthese = "/api/v1/deliberations/" + id + "/synthese";
    mockMvc.perform(get(synthese).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.anneePrecedente").doesNotExist());

    // Étant donné la délibération ING1 de 2025-2026, clôturée, avec Alice admise
    ContexteEcole.definir(ecole);
    AnneeAcademique a2025 = persister(new AnneeAcademique("2025-2026",
        LocalDate.of(2025, 10, 1), LocalDate.of(2026, 7, 31)));
    Deliberation d2025 = clotureeAnterieure(a2025, ing1);
    situationAnterieure(d2025, inscriptionAnterieure("ETU-0001", a2025, ing1));
    em.flush();

    mockMvc.perform(get(synthese).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.anneePrecedente.deliberationId").value(d2025.getId()))
        .andExpect(jsonPath("$.anneePrecedente.anneeCode").value("2025-2026"))
        .andExpect(jsonPath("$.anneePrecedente.situations").value(1))
        .andExpect(jsonPath("$.anneePrecedente.parResultat.ADMIS").value(1));
  }

  @Test
  void leRattrapageNeChangePlusUneFoisLaSeanceOuverte() throws Exception {
    Seance seance = seanceOuverte();
    String rattrapage = "/api/v1/deliberations/" + seance.id() + "/rattrapage";
    mockMvc.perform(get(rattrapage).with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modifiable").value(false));
    saisirRattrapage(seance.id(), gestionnaire,
            noteRat(inscriptionPedagogique("ETU-0002", "EC-PROG1"), "12"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("RATTRAPAGE_CLOS"));
  }

  @Test
  void laPreDeliberationSuitLesReglesActivesJusquALaSeanceQuiLesFige() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());

    // Quand le consultant puis le gestionnaire lancent la pré-délibération
    lancer(id, consultant).andExpect(status().isForbidden());
    lancer(id, gestionnaire)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.situations").value(2))
        .andExpect(jsonPath("$.parEtat.ADMIS").value(1))
        .andExpect(jsonPath("$.parEtat.A_DELIBERER").value(1))
        .andExpect(jsonPath("$.incompletes").value(0))
        .andExpect(jsonPath("$.sansRegle[*].matricule", contains("ETU-0003")))
        .andExpect(jsonPath("$.figee").value(true));

    // Alors la délibération est pré-délibérée, avec ses versions figées
    mockMvc.perform(get("/api/v1/deliberations/" + id).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("PRE_DELIBEREE"))
        .andExpect(jsonPath("$.parametres.version").value(1))
        .andExpect(jsonPath("$.regles[*].code", contains("ING1-TC")))
        .andExpect(jsonPath("$.regles[0].conditions[0].variable").value("CREDITS_ANNUELS"))
        .andExpect(jsonPath("$.regles[0].conditions[0].valeur").value(7))
        .andExpect(jsonPath("$.regles[0].conditions[0].seuilLimite").value(4))
        .andExpect(jsonPath("$.delaiReclamationJours").value(15))
        .andExpect(jsonPath("$.finDelaiReclamation").doesNotExist())
        .andExpect(jsonPath("$.reouverture").doesNotExist())
        .andExpect(jsonPath("$.datePreDeliberation").isNotEmpty());
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/situations").with(jeton(consultant))
            .param("etat", "A_DELIBERER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].matricule", contains("ETU-0002")))
        .andExpect(jsonPath("$[0].explication")
            .value("crédits annuels 4 < 7 ; seuil limite 4 ; règle ING1-TC version 1"));

    // Quand une version 2 de la règle remplace la première après la pré-délibération
    ContexteEcole.definir(ecole);
    ReglePassage v2 = regle.nouvelleVersion(2);
    regle.archiver();
    em.flush();
    v2.activer(LocalDateTime.of(2026, 12, 1, 8, 0));
    persister(v2);
    em.flush();

    // Alors la séance ne s'ouvre pas sur des situations calculées avec l'ancienne version
    SessionUtilisateur president = session(sansRole("president@dlb.test", "Paule"));
    SessionUtilisateur membre = session(sansRole("membre@dlb.test", "Marc"));
    SessionUtilisateur administrateur = session(avecRole("admin@dlb.test", "JURY_CONSTITUER"));
    constituer(id, administrateur, idDe(president), idDe(membre)).andExpect(status().isOk());
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PRE_DELIBERATION_A_RELANCER"));

    // Quand la pré-délibération est relancée : elle reprend la version active (décision 0041)
    lancer(id, gestionnaire)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.situations").value(2))
        .andExpect(jsonPath("$.figee").value(true));
    em.flush();
    em.clear();
    mockMvc.perform(get("/api/v1/deliberations/" + id).with(jeton(consultant)))
        .andExpect(jsonPath("$.regles[0].version").value(2))
        .andExpect(jsonPath("$.versionsFigees").value(false));

    // Alors chaque situation a une version 2, et la séance s'ouvre en figeant les versions
    ContexteEcole.executerPour(ecole, () -> {
      assertThat(situations.enVigueur(id))
          .extracting(s -> s.getInscriptionAnnuelle().getEtudiant().getMatricule(),
              SituationAcademique::getNumeroVersion,
              s -> s.getProposition().getRegle().getVersion())
          .containsExactlyInAnyOrder(tuple("ETU-0001", 2, 2), tuple("ETU-0002", 2, 2));
      assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
              "Deliberation", id, "PRE_"))
          .extracting(JournalAudit::getAction)
          .containsExactly("PRE_DELIBERATION", "PRE_DELIBERATION");
      return null;
    });
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.versionsFigees").value(true));
    lancer(id, gestionnaire).andExpect(status().isUnprocessableEntity());
  }

  @Test
  void leJuryNAQueSesDroitsSurSaDeliberationEtLePresidentOuvreLaSeance() throws Exception {
    // Étant donné une délibération pré-délibérée d'ING1 et celle d'ING2
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    ContexteEcole.definir(ecole); // effacé par le filtre après chaque requête
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, ing1.getCycle()));
    Long autre = persister(new Deliberation(annee, ing2)).getId();
    // et trois comptes sans rôle, dont un désactivé
    SessionUtilisateur president = session(sansRole("president@dlb.test", "Paule"));
    SessionUtilisateur membre = session(sansRole("membre@dlb.test", "Marc"));
    Utilisateur inactif = sansRole("inactif@dlb.test", "Ines");
    inactif.desactiver();
    utilisateurs.save(inactif);
    SessionUtilisateur administrateur = session(avecRole("admin@dlb.test", "JURY_CONSTITUER"));
    em.flush();

    // Quand l'administrateur constitue le jury, d'abord avec le compte désactivé
    constituer(id, administrateur, idDe(president), idDe(membre), inactif.getId())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("JURY_INVALIDE"));
    constituer(id, gestionnaire, idDe(president), idDe(membre))
        .andExpect(status().isForbidden());
    constituer(id, administrateur, idDe(president), idDe(membre))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.jury[*].nomComplet", contains("Paule Exemple", "Marc Exemple")))
        .andExpect(jsonPath("$.jury[*].qualite", contains("PRESIDENT", "MEMBRE")));
    em.flush();

    // Alors chacun est prévenu par courriel
    ContexteEcole.executerPour(ecole, () -> {
      assertThat(courriels.findAll())
          .filteredOn(c -> c.getType() == TypeCourriel.DESIGNATION_JURY)
          .extracting(Courriel::getDestinataire)
          .containsExactlyInAnyOrder("president@dlb.test", "membre@dlb.test");
      return null;
    });
    // et par la cloche (décision 0039) : chacun ne voit que sa notification
    mockMvc.perform(get("/api/v1/notifications/non-lues").with(jeton(president)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nombre").value(1));
    mockMvc.perform(get("/api/v1/notifications").with(jeton(president)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].type").value("JURY_DESIGNATION"))
        .andExpect(jsonPath("$.content[0].message")
            .value("Vous présidez le jury de ING1 2026-2027."))
        .andExpect(jsonPath("$.content[0].deliberationId").value(id.intValue()))
        .andExpect(jsonPath("$.content[0].lue").value(false));
    mockMvc.perform(get("/api/v1/notifications").with(jeton(membre)))
        .andExpect(jsonPath("$.content[0].message")
            .value("Vous êtes membre du jury de ING1 2026-2027."));
    mockMvc.perform(get("/api/v1/notifications").with(jeton(administrateur)))
        .andExpect(jsonPath("$.totalElements").value(0));
    mockMvc.perform(post("/api/v1/notifications/lues").with(jeton(president)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nombre").value(1));
    mockMvc.perform(get("/api/v1/notifications/non-lues").with(jeton(president)))
        .andExpect(jsonPath("$.nombre").value(0));
    // Le membre voit sa délibération, et seulement elle
    mockMvc.perform(get("/api/v1/deliberations").with(jeton(membre)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id", contains(id.intValue())));
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/situations").with(jeton(membre)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)));
    mockMvc.perform(get("/api/v1/deliberations/" + autre).with(jeton(membre)))
        .andExpect(status().isForbidden());
    // Le membre n'ouvre pas la séance, le président si
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(membre)))
        .andExpect(status().isForbidden());
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("EN_SEANCE"))
        .andExpect(jsonPath("$.dateSeance").isNotEmpty());
    // Ensuite, la pré-délibération ne se relance plus
    lancer(id, gestionnaire)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
  }

  @Test
  void leConstituteurDuJuryLitLaDeliberationEtLesComptesActifsMaisPasLesDossiers()
      throws Exception {
    // Étant donné une délibération pré-délibérée et trois comptes sans rôle, dont un désactivé
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    ContexteEcole.definir(ecole); // effacé par le filtre après chaque requête
    SessionUtilisateur president = session(sansRole("president@dlb.test", "Paule"));
    Utilisateur membre = utilisateurs.save(sansRole("membre@dlb.test", "Marc"));
    Utilisateur inactif = sansRole("inactif@dlb.test", "Ines");
    inactif.desactiver();
    utilisateurs.save(inactif);
    // et un administrateur qui n'a que JURY_CONSTITUER (décision 0030)
    SessionUtilisateur administrateur = session(avecRole("admin@dlb.test", "JURY_CONSTITUER"));
    em.flush();

    // Alors il lit la liste et la délibération, mais pas les dossiers
    mockMvc.perform(get("/api/v1/deliberations").with(jeton(administrateur)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].id", contains(id.intValue())));
    mockMvc.perform(get("/api/v1/deliberations/" + id).with(jeton(administrateur)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id));
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/situations")
            .with(jeton(administrateur)))
        .andExpect(status().isForbidden());
    // Les comptes désignables sont les comptes actifs de l'école, sans UTILISATEUR_GERER
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/comptes-designables")
            .with(jeton(administrateur)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].email", hasItems("president@dlb.test", "membre@dlb.test",
            "admin@dlb.test")))
        .andExpect(jsonPath("$[*].email", not(hasItem("inactif@dlb.test"))))
        .andExpect(jsonPath("$[?(@.email == 'membre@dlb.test')].nomComplet",
            contains("Marc Exemple")));
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/comptes-designables")
            .with(jeton(president)))
        .andExpect(status().isForbidden());

    // Quand il constitue le jury, puis que le membre est désactivé
    constituer(id, administrateur, idDe(president), membre.getId())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.jury[*].compteActif", contains(true, true)));
    ContexteEcole.definir(ecole);
    Utilisateur aDesactiver = utilisateurs.findById(membre.getId()).orElseThrow();
    aDesactiver.desactiver();
    utilisateurs.save(aDesactiver);
    em.flush();

    // Alors la délibération signale le compte inactif
    mockMvc.perform(get("/api/v1/deliberations/" + id).with(jeton(administrateur)))
        .andExpect(jsonPath("$.jury[*].nomComplet", contains("Paule Exemple", "Marc Exemple")))
        .andExpect(jsonPath("$.jury[*].compteActif", contains(true, false)));
  }

  @Test
  void moiListeLesJurysOuLUtilisateurEstDesigne() throws Exception {
    Seance seance = seanceOuverte();

    mockMvc.perform(get("/api/v1/moi").with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.jurys.length()").value(1))
        .andExpect(jsonPath("$.jurys[0].deliberationId").value(seance.id()))
        .andExpect(jsonPath("$.jurys[0].qualite").value("PRESIDENT"))
        .andExpect(jsonPath("$.jurys[0].annee").value("2026-2027"))
        .andExpect(jsonPath("$.jurys[0].niveau").value("ING1"))
        .andExpect(jsonPath("$.jurys[0].statut").value("EN_SEANCE"));
    mockMvc.perform(get("/api/v1/moi").with(jeton(seance.membre())))
        .andExpect(jsonPath("$.jurys[0].qualite").value("MEMBRE"));
    mockMvc.perform(get("/api/v1/moi").with(jeton(gestionnaire)))
        .andExpect(jsonPath("$.jurys").isEmpty());
  }

  @Test
  void leGestionnaireOuvreLaSeanceSeulementAvecUnJuryConstitue() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(gestionnaire)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
    lancer(id, gestionnaire).andExpect(status().isOk());
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(gestionnaire)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("JURY_INVALIDE"));
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(consultant)))
        .andExpect(status().isForbidden());
  }

  @Test
  void unRelevementCreeUneVersion2PuisLeJuryStatueAvecMotif() throws Exception {
    Seance seance = seanceOuverte();
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    Long situationV1 = bruno.get("id").asLong();
    JsonNode dossier = lireJson(mockMvc.perform(get("/api/v1/situations/" + situationV1)
            .with(jeton(seance.membre())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.options[0].ec").value("EC-PROG1"))
        .andExpect(jsonPath("$.options[0].noteCible").value(10.0))
        .andExpect(jsonPath("$.uesPrioritaires[0].ue").value("UE-INF1")));
    Long prog = dossier.get("options").get(0).get("resultatEcId").asLong();
    Long algo = ecDe(dossier, "EC-ALGO1");
    int verrou = bruno.get("verrou").asInt();

    // Refus : sans qualité de jury, note plus basse, sans motif, EC déjà validé
    relever(prog, seance.consultantJury(), "10", "Erreur de report", verrou)
        .andExpect(status().isForbidden());
    relever(prog, seance.membre(), "4.50", "Erreur de report", verrou)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("RELEVEMENT_INVALIDE"));
    relever(prog, seance.membre(), "10", " ", verrou)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("MOTIF_OBLIGATOIRE"));
    relever(algo, seance.membre(), "15", "Erreur de report", verrou)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("RELEVEMENT_INVALIDE"));

    // Quand le membre relève EC-PROG1 de 5 à 10
    JsonNode v2 = lireJson(relever(prog, seance.membre(), "10", "Erreur de report", verrou)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enVigueur").value(true))
        .andExpect(jsonPath("$.situation.version").value(2))
        .andExpect(jsonPath("$.situation.creditsAnnuels").value(7))
        .andExpect(jsonPath("$.situation.etatPropose").value("ADMIS"))
        .andExpect(jsonPath("$.relevements[0].ancienneValeur").value(5.0))
        .andExpect(jsonPath("$.relevements[0].nouvelleValeur").value(10.0))
        .andExpect(jsonPath("$.versions[*].numero", contains(1, 2))));
    // Alors la note calculée reste 5, la note relevée 10 ; la version 1 reste consultable
    assertThat(ecVue(v2, "EC-PROG1").get("noteEC").decimalValue())
        .isEqualByComparingTo("5.00");
    assertThat(ecVue(v2, "EC-PROG1").get("noteRelevee").decimalValue())
        .isEqualByComparingTo("10.00");
    mockMvc.perform(get("/api/v1/situations/" + situationV1).with(jeton(seance.membre())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enVigueur").value(false))
        .andExpect(jsonPath("$.situation.etatPropose").value("A_DELIBERER"));
    // La version 1 ne se décide plus
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "ADMIS", "Vu", verrou)
        .andExpect(status().isConflict());

    // Quand le jury statue sur la version 2 (chaque requête a son contexte de persistance)
    em.flush();
    em.clear();
    Long proposition2 = v2.get("situation").get("propositionId").asLong();
    int verrou2 = v2.get("situation").get("verrou").asInt();
    statuer(proposition2, seance.membre(), "AJOURNE", "", verrou2)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("MOTIF_OBLIGATOIRE"));
    statuer(proposition2, seance.membre(), "SOUS_CONDITION", "Reprise exigée", verrou2)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("UE_EXIGEES_INCOHERENTES"));
    statuer(proposition2, seance.membre(), "AJOURNE", "Absences répétées", verrou2)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.decision.etat").value("AJOURNE"))
        .andExpect(jsonPath("$.decision.change").value(true))
        .andExpect(jsonPath("$.decision.auteur").value("Marc Exemple"))
        .andExpect(jsonPath("$.situation.etatRetenu").value("AJOURNE"));
    // Le même verrou ne sert plus : la décision l'a fait avancer
    em.flush();
    em.clear();
    statuer(proposition2, seance.membre(), "ADMIS", "Revu", verrou2)
        .andExpect(status().isConflict());
    em.flush();

    ContexteEcole.executerPour(ecole, () -> {
      assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
              "ResultatEC", prog, "RELEVEMENT"))
          .singleElement().satisfies(e -> assertThat(e.getMotif()).isEqualTo("Erreur de report"));
      assertThat(em.createQuery("select count(j) from JournalAudit j where j.action = "
          + "'DECISION_JURY' and j.deliberationId = :d", Long.class)
          .setParameter("d", seance.id()).getSingleResult()).isEqualTo(1L);
      return null;
    });
  }

  @Test
  void leJuryConfirmeEnLotSansDossierADelibererEtGardeSesMembresQuiOntStatue()
      throws Exception {
    Seance seance = seanceOuverte();
    Long alice = situation(seance.id(), "ETU-0001").get("propositionId").asLong();
    Long bruno = situation(seance.id(), "ETU-0002").get("propositionId").asLong();

    confirmer(seance.id(), seance.membre(), "Conforme", alice, bruno)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("DECISION_INVALIDE"));
    confirmer(seance.id(), seance.membre(), "Conforme", alice)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.decisions").value(1));
    confirmer(seance.id(), seance.membre(), "Conforme", alice)
        .andExpect(status().isUnprocessableEntity());
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/situations")
            .with(jeton(seance.president())).param("etat", "ADMIS"))
        .andExpect(jsonPath("$[0].etatDecide").value("ADMIS"))
        .andExpect(jsonPath("$[0].etatRetenu").value("ADMIS"));

    // Le membre qui a statué ne peut pas être retiré du jury
    SessionUtilisateur autre = session(sansRole("autre@dlb.test", "Anne"));
    constituer(seance.id(), seance.administrateur(), idDe(seance.president()), idDe(autre))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("JURY_INVALIDE"));
    constituer(seance.id(), seance.administrateur(), idDe(seance.president()),
            idDe(seance.membre()), idDe(autre))
        .andExpect(status().isOk());
  }

  @Test
  void leJuryNeStatuePasAvantLOuvertureDeLaSeance() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    SessionUtilisateur president = session(sansRole("p@dlb.test", "Paule"));
    SessionUtilisateur membre = session(sansRole("m@dlb.test", "Marc"));
    SessionUtilisateur administrateur = session(avecRole("a@dlb.test", "JURY_CONSTITUER"));
    constituer(id, administrateur, idDe(president), idDe(membre)).andExpect(status().isOk());
    JsonNode alice = situation(id, "ETU-0001");

    statuer(alice.get("propositionId").asLong(), membre, "ADMIS", "Conforme",
            alice.get("verrou").asInt())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
  }

  // --- Clôture (lot 4) ---

  @Test
  void laValidationAttendLesDossiersADelibererEtLesInscritsSansSituation() throws Exception {
    Seance seance = seanceOuverte();

    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/synthese")
            .with(jeton(seance.membre())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.inscrits").value(3))
        .andExpect(jsonPath("$.situations").value(2))
        .andExpect(jsonPath("$.parResultat.ADMIS").value(1))
        .andExpect(jsonPath("$.parResultat.A_DELIBERER").value(1))
        .andExpect(jsonPath("$.enAttente[0].matricule").value("ETU-0002"))
        .andExpect(jsonPath("$.sansSituation[0].matricule").value("ETU-0003"))
        .andExpect(jsonPath("$.validable").value(false));
    // Un membre n'a pas DELIB_VALIDER ; le président est refusé tant que des dossiers attendent
    valider(seance.id(), seance.membre()).andExpect(status().isForbidden());
    valider(seance.id(), seance.president())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("DOSSIERS_EN_ATTENTE"));
    assertThat(acquisDeLaDeliberation()).isZero();
  }

  @Test
  void lePresidentClotureEnregistreLesAcquisPuisLeGestionnairePublie() throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE",
            "Résultats insuffisants", bruno.get("verrou").asInt())
        .andExpect(status().isOk());

    valider(seance.id(), seance.president())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.synthese.parResultat.ADMIS").value(1))
        .andExpect(jsonPath("$.synthese.parResultat.AJOURNE").value(2))
        .andExpect(jsonPath("$.acquisEnregistres").value(3))
        .andExpect(jsonPath("$.acquisExistants").value(0));
    // Alice : EC-ALGO1 et EC-PROG1 ; Bruno : EC-ALGO1 ; Chloé : rien
    assertThat(acquisDeLaDeliberation()).isEqualTo(3);
    assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "Deliberation", seance.id(), "DELIBERATION_CLOTUREE"))
        .hasSize(1);
    // Clôturée : plus de décision ni de seconde validation
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "ADMIS", "Revu",
            bruno.get("verrou").asInt())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("DELIBERATION_NON_MODIFIABLE"));
    valider(seance.id(), seance.president())
        .andExpect(jsonPath("$.code").value("DELIBERATION_NON_MODIFIABLE"));

    // Données du PV : ordre alphabétique, astérisque sur la décision du jury, annexe
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/pv/donnees")
            .with(jeton(gestionnaire)))
        .andExpect(status().isForbidden());
    SessionUtilisateur scolarite = session(avecRole("pv@dlb.test", "PV_GENERER"));
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/pv/donnees")
            .with(jeton(scolarite)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.regles.length()").value(2))
        .andExpect(jsonPath("$.regles[?(@.code == 'ING1-TC')].conditions[0]")
            .value("CREDITS_ANNUELS >= 7 (seuil limite 4)"))
        .andExpect(jsonPath("$.jury[0].qualite").value("PRESIDENT"))
        .andExpect(jsonPath("$.resultats[*].matricule")
            .value(org.hamcrest.Matchers.contains("ETU-0001", "ETU-0002", "ETU-0003")))
        .andExpect(jsonPath("$.resultats[0].modifie").value(false))
        .andExpect(jsonPath("$.resultats[1].proposition").value("A_DELIBERER"))
        .andExpect(jsonPath("$.resultats[1].resultat").value("AJOURNE"))
        .andExpect(jsonPath("$.resultats[1].modifie").value(true))
        .andExpect(jsonPath("$.decisions[0].motif").value("Résultats insuffisants"))
        .andExpect(jsonPath("$.datePublication").doesNotExist());

    pvSigne(seance);
    JsonNode publiee = lireJson(publier(seance.id(), scolarite)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.datePublication").isNotEmpty()));
    // Fin du délai : publication + 15 jours (décision 0033)
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id()).with(jeton(consultant)))
        .andExpect(jsonPath("$.finDelaiReclamation").value(LocalDate
            .parse(publiee.get("datePublication").asText()).plusDays(15).toString()));
    publier(seance.id(), scolarite)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
    // Le jury est prévenu de la publication par la cloche (décision 0039)
    mockMvc.perform(get("/api/v1/notifications").with(jeton(seance.membre())))
        .andExpect(jsonPath("$.content[0].type").value("RESULTATS_PUBLIES"))
        .andExpect(jsonPath("$.content[0].deliberationId").value(seance.id().intValue()));
  }

  @Test
  void lesDettesDeLaDerniereDeliberationClotureeSontReportees() throws Exception {
    EC maths = persister(new EC("EC-MATH0", "Mathématiques"));
    AnneeAcademique a2024 = persister(new AnneeAcademique("2024-2025",
        LocalDate.of(2024, 10, 1), LocalDate.of(2025, 7, 31)));
    AnneeAcademique a2025 = persister(new AnneeAcademique("2025-2026",
        LocalDate.of(2025, 10, 1), LocalDate.of(2026, 7, 31)));
    // 2024-2025 : Alice doit EC-MATH0 ; 2025-2026 : Alice n'a plus de dette, Bruno doit EC-MATH0
    Deliberation d2024 = clotureeAnterieure(a2024, ing1);
    situationAnterieure(d2024, inscriptionAnterieure("ETU-0001", a2024, ing1),
        new Dette(maths, 3, ing1, a2024));
    Deliberation d2025 = clotureeAnterieure(a2025, ing1);
    situationAnterieure(d2025, inscriptionAnterieure("ETU-0001", a2025, ing1));
    situationAnterieure(d2025, inscriptionAnterieure("ETU-0002", a2025, ing1),
        new Dette(maths, 3, ing1, a2025));
    em.flush();

    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());

    JsonNode dossier = lireJson(mockMvc.perform(get("/api/v1/situations/"
        + situation(id, "ETU-0002").get("id").asLong()).with(jeton(gestionnaire)))
        .andExpect(status().isOk()));
    // EC-PROG1 non validé cette année, EC-MATH0 reporté de l'année précédente
    assertThat(dossier.get("dettes")).extracting(x -> x.get("ec").asText(),
            x -> x.get("anneeOrigine").asText())
        .containsExactlyInAnyOrder(tuple("EC-PROG1", "2026-2027"),
            tuple("EC-MATH0", "2025-2026"));
    // La dette de 2024-2025 est remboursée : la délibération de 2025-2026 n'en a plus
    JsonNode alice = lireJson(mockMvc.perform(get("/api/v1/situations/"
        + situation(id, "ETU-0001").get("id").asLong()).with(jeton(gestionnaire))));
    assertThat(alice.get("dettes")).isEmpty();
  }

  @Test
  void laPreDeliberationRattacheLesReprisesASaDette() throws Exception {
    // ING2 : David reprend EC-PROG1, dû depuis 2025-2026 ; Emma le reprend sans historique
    ContexteEcole.definir(ecole);
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, ing1.getCycle()));
    Filiere t2 = persister(new Filiere("T2", "Tronc commun 2", ing1.getCycle(),
        List.of(ing2)));
    EC prog = em.createQuery("select e from EC e where e.codeEC = 'EC-PROG1'", EC.class)
        .getSingleResult();
    AnneeAcademique a2025 = persister(new AnneeAcademique("2025-2026",
        LocalDate.of(2025, 10, 1), LocalDate.of(2026, 7, 31)));
    Etudiant david = persister(new Etudiant("ETU-0004", "Exemple", "David", null));
    Etudiant emma = persister(new Etudiant("ETU-0005", "Exemple", "Emma", null));
    InscriptionAnnuelle davidAvant = persister(new InscriptionAnnuelle(david, a2025,
        new Placement(ing1, regle.getFiliere(), null, null), StatutInscription.NOUVEAU, null,
        null));
    Deliberation d2025 = clotureeAnterieure(a2025, ing1);
    situationAnterieure(d2025, davidAvant, new Dette(prog, 3, ing1, a2025));
    InscriptionPedagogique repriseDavid = reprise(david, ing2, t2, "EC-PROG1", "14");
    InscriptionPedagogique repriseEmma = reprise(emma, ing2, t2, "EC-PROG1", "9");
    ReglePassage r2 = new ReglePassage("ING2-T2", "Passage ING2", ing2, t2, null,
        LocalDate.of(2026, 10, 1), OperateurLogique.ET, List.of(new ConditionRegle(1,
            VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.ONE,
            false, null, null, null)));
    r2.activer(LocalDateTime.of(2026, 10, 1, 8, 0));
    persister(r2);
    em.flush();
    assertThat(repriseDavid.getDetteId()).isNull();

    Long id = lireId(mockMvc.perform(post("/api/v1/deliberations").with(jeton(gestionnaire))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"anneeId\":" + annee.getId() + ",\"niveauId\":" + ing2.getId() + "}"))
        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.reprisesRattachees").value(1))
        .andExpect(jsonPath("$.reprisesSansDette[0].matricule").value("ETU-0005"))
        .andExpect(jsonPath("$.reprisesSansDette[0].ec").value("EC-PROG1"));

    ContexteEcole.definir(ecole);
    em.flush();
    em.clear();
    Long dette = em.createQuery("select d.id from Dette d where d.situation.deliberationId = "
        + d2025.getId(), Long.class).getSingleResult();
    assertThat(em.find(InscriptionPedagogique.class, repriseDavid.getId()).getDetteId())
        .isEqualTo(dette);
    assertThat(em.find(InscriptionPedagogique.class, repriseEmma.getId()).getDetteId())
        .isNull();
    // La reprise validée rembourse la dette : elle n'est pas reportée
    JsonNode dossier = lireJson(mockMvc.perform(get("/api/v1/situations/"
        + situation(id, "ETU-0004").get("id").asLong()).with(jeton(gestionnaire))));
    assertThat(dossier.get("dettes")).isEmpty();
  }

  /** Délibération clôturée d'une année antérieure, construite sans passer par l'API. */
  private Deliberation clotureeAnterieure(AnneeAcademique anneeAnterieure, Niveau niveau) {
    ContexteEcole.definir(ecole);
    LocalDateTime fin = anneeAnterieure.getDateFin().atTime(9, 0);
    Deliberation close = new Deliberation(anneeAnterieure, niveau);
    close.retenirVersions(em.createQuery("select p from ParametreDeliberation p",
        ParametreDeliberation.class).getSingleResult(), List.of(regle));
    close.marquerPreDeliberee(fin.minusDays(2));
    String suffixe = anneeAnterieure.getCode() + "." + niveau.getCode();
    Utilisateur president = utilisateurs.save(sansRole("p" + suffixe + "@dlb.test", "Paul"));
    Utilisateur membre = utilisateurs.save(sansRole("m" + suffixe + "@dlb.test", "Mia"));
    close.constituerJury(president.getId(), List.of(membre.getId()),
        fin.toLocalDate().minusDays(2));
    close.ouvrirSeance(fin.minusDays(1));
    close.cloturer(fin);
    return persister(close);
  }

  private InscriptionAnnuelle inscriptionAnterieure(String matricule,
      AnneeAcademique anneeAnterieure, Niveau niveau) {
    Etudiant etudiant = em.createQuery("select e from Etudiant e where e.matricule = :m",
        Etudiant.class).setParameter("m", matricule).getSingleResult();
    return persister(new InscriptionAnnuelle(etudiant, anneeAnterieure,
        new Placement(niveau, regle.getFiliere(), null, null), StatutInscription.NOUVEAU, null,
        null));
  }

  private void situationAnterieure(Deliberation close, InscriptionAnnuelle ia,
      Dette... dettes) {
    situations.enregistrer(close.getId(), new SituationAcademique(ia, List.of(),
            List.of(dettes), 0, 0, null),
        new PropositionDecision(EtatDecision.ADMIS, "Admis", regle, List.of()));
  }

  /** Inscription de l'année en ING2, avec la reprise d'un EC d'ING1 et sa note. */
  private InscriptionPedagogique reprise(Etudiant etudiant, Niveau niveau, Filiere filiere,
      String codeEC, String note) {
    InscriptionAnnuelle ia = persister(new InscriptionAnnuelle(etudiant, annee,
        new Placement(niveau, filiere, null, null), StatutInscription.NOUVEAU, null, null));
    Enseignement e = em.createQuery("select e from Enseignement e where e.ec.codeEC = :c",
        Enseignement.class).setParameter("c", codeEC).getSingleResult();
    InscriptionPedagogique ip = persister(new InscriptionPedagogique(ia, e,
        MotifInscriptionEC.DETTE, null));
    SessionEvaluation normale = em.createQuery(
        "select s from SessionEvaluation s where s.type = :t", SessionEvaluation.class)
        .setParameter("t", TypeSession.NORMALE).getSingleResult();
    Evaluation ev = persister(new Evaluation(e.getTypesEvaluation().getFirst(), normale,
        "SN " + codeEC + " " + etudiant.getMatricule(), null));
    persister(new Note(ip, ev, new BigDecimal(note), StatutNote.PRESENT, OrigineNote.IMPORT,
        LocalDateTime.of(2027, 1, 25, 10, 0), null));
    return ip;
  }

  // --- Réclamations et réouverture (lot 5) ---

  @Test
  void laRechercheGlobaleSuitLaPermissionDeChaqueRubrique() throws Exception {
    // Étant donné une délibération publiée et une réclamation de Bruno
    Seance seance = clotureeEtPubliee();
    SessionUtilisateur scolarite = session(avecRole("cherche-rec@dlb.test", "RECLAMATION_TRAITER"));
    SessionUtilisateur administrateur = session(avecRole("cherche-admin@dlb.test",
        "UTILISATEUR_GERER"));
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    JsonNode dossierBruno = lireJson(mockMvc.perform(get("/api/v1/situations/"
        + bruno.get("id").asLong()).with(jeton(gestionnaire))));
    reclamer(seance.id(), scolarite, bruno.get("inscriptionAnnuelleId").asLong(),
        ecDe(dossierBruno, "EC-PROG1")).andExpect(status().isCreated());

    // Le consultant trouve l'étudiant, avec son dossier, et la délibération ; ni compte ni
    // réclamation
    mockMvc.perform(get("/api/v1/recherche").with(jeton(consultant)).param("q", "bruno"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etudiants[0].matricule").value("ETU-0002"))
        .andExpect(jsonPath("$.etudiants[0].deliberationId").value(seance.id()))
        .andExpect(jsonPath("$.etudiants[0].situationId").value(bruno.get("id").asLong()))
        .andExpect(jsonPath("$.etudiants[0].niveauCode").value("ING1"))
        .andExpect(jsonPath("$.comptes").isEmpty())
        .andExpect(jsonPath("$.reclamations").isEmpty());
    mockMvc.perform(get("/api/v1/recherche").with(jeton(consultant)).param("q", "Ingénieur"))
        .andExpect(jsonPath("$.deliberations[0].id").value(seance.id()))
        .andExpect(jsonPath("$.deliberations[0].anneeCode").value("2026-2027"));

    // La scolarité trouve la réclamation par son numéro ou le nom, sans voir les étudiants
    mockMvc.perform(get("/api/v1/recherche").with(jeton(scolarite)).param("q", "rec-2026"))
        .andExpect(jsonPath("$.reclamations[0].numero").value("REC-2026-2027-0001"))
        .andExpect(jsonPath("$.reclamations[0].deliberationId").value(seance.id()))
        .andExpect(jsonPath("$.etudiants").isEmpty())
        .andExpect(jsonPath("$.deliberations").isEmpty());
    mockMvc.perform(get("/api/v1/recherche").with(jeton(scolarite)).param("q", "Bruno Exe"))
        .andExpect(jsonPath("$.reclamations[0].matricule").value("ETU-0002"));

    // L'administrateur des comptes trouve les comptes
    mockMvc.perform(get("/api/v1/recherche").with(jeton(administrateur)).param("q", "cherche-rec"))
        .andExpect(jsonPath("$.comptes[0].email").value("cherche-rec@dlb.test"))
        .andExpect(jsonPath("$.etudiants").isEmpty());

    // Texte trop court : rien ; trop long : refusé
    mockMvc.perform(get("/api/v1/recherche").with(jeton(consultant)).param("q", " b "))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etudiants").isEmpty());
    mockMvc.perform(get("/api/v1/recherche").with(jeton(consultant))
            .param("q", "x".repeat(101)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void uneReclamationFondeeRouvreLaDeliberationEtLaNouvelleClotureRealigneLesAcquis()
      throws Exception {
    Seance seance = clotureeEtPubliee();
    SessionUtilisateur scolarite = session(avecRole("rec@dlb.test", "RECLAMATION_TRAITER"));
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    JsonNode dossierBruno = lireJson(mockMvc.perform(get("/api/v1/situations/"
        + bruno.get("id").asLong()).with(jeton(gestionnaire))));

    // Bruno conteste sa note d'EC-PROG1
    JsonNode reclamation = lireJson(reclamer(seance.id(), scolarite,
            bruno.get("inscriptionAnnuelleId").asLong(), ecDe(dossierBruno, "EC-PROG1"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numero").value("REC-2026-2027-0001"))
        .andExpect(jsonPath("$.statut").value("RECUE"))
        .andExpect(jsonPath("$.ec").value("EC-PROG1")));
    Long reclamationId = reclamation.get("id").asLong();
    rouvrir(seance.id(), seance.president(), reclamationId)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("RECLAMATION_INVALIDE"));
    mockMvc.perform(post("/api/v1/reclamations/" + reclamationId + "/demande-reouverture")
            .with(jeton(scolarite)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"motif\":\"Copie vérifiée : 12 et non 5\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("EN_INSTRUCTION"));
    rouvrir(seance.id(), seance.membre(), reclamationId).andExpect(status().isForbidden());
    rouvrir(seance.id(), seance.president(), reclamationId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dateReouverture").isNotEmpty());
    // La délibération rouverte nomme sa réclamation (décision 0033)
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id()).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ROUVERTE"))
        .andExpect(jsonPath("$.reouverture.numero").value("REC-2026-2027-0001"))
        .andExpect(jsonPath("$.reouverture.matricule").value("ETU-0002"))
        .andExpect(jsonPath("$.reouverture.motif").isNotEmpty());
    cloturerReclamation(reclamationId, scolarite, "ACCEPTEE")
        .andExpect(status().isUnprocessableEntity());

    // Corrections importées : Bruno 5 → 12 en EC-PROG1, Alice 11 → 6 en EC-PROG1
    corrigerNote("ETU-0002", "EC-PROG1", "12");
    corrigerNote("ETU-0001", "EC-PROG1", "6");
    recalculer(bruno.get("id").asLong(), seance.membre(), bruno.get("verrou").asInt())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.situation.version").value(2))
        .andExpect(jsonPath("$.situation.etatPropose").value("ADMIS"));
    JsonNode alice = situation(seance.id(), "ETU-0001");
    recalculer(alice.get("id").asLong(), gestionnaire, alice.get("verrou").asInt())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.situation.etatPropose").value("A_DELIBERER"));
    JsonNode alice2 = situation(seance.id(), "ETU-0001");
    statuer(alice2.get("propositionId").asLong(), seance.membre(), "AJOURNE",
            "Note corrigée", alice2.get("verrou").asInt())
        .andExpect(status().isOk());

    // Nouvelle clôture : + EC-PROG1 de Bruno, − EC-PROG1 d'Alice
    valider(seance.id(), seance.president())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.acquisEnregistres").value(1))
        .andExpect(jsonPath("$.acquisRetires").value(1));
    assertThat(acquisDeLaDeliberation()).isEqualTo(3);
    cloturerReclamation(reclamationId, scolarite, "ACCEPTEE")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ACCEPTEE"));
    cloturerReclamation(reclamationId, scolarite, "REJETEE")
        .andExpect(status().isUnprocessableEntity());
    SessionUtilisateur pv = session(avecRole("pv2@dlb.test", "PV_GENERER"));
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/pv/donnees")
            .with(jeton(pv)))
        .andExpect(jsonPath("$.datePublication").doesNotExist())
        .andExpect(jsonPath("$.reouvertures[0].reclamation").value("REC-2026-2027-0001"))
        .andExpect(jsonPath("$.resultats[1].resultat").value("ADMIS"));
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/reclamations")
            .with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].autoriseePar").isNotEmpty());

    // Relevés de Bruno (M8, lot 3) : la version 2 mentionne la réclamation, la version 1 non
    String releve2 = releve(bruno.get("id").asLong(), null, gestionnaire);
    assertThat(releve2).contains("Exemple Bruno", "version 2", "(en vigueur)",
        "REC-2026-2027-0001 : Note mal reportée · Traitée", "Admis");
    String releve1 = releve(bruno.get("id").asLong(), 1, gestionnaire);
    assertThat(releve1).contains("(remplacée)").doesNotContain("REC-2026-2027-0001");
  }

  @Test
  void uneReclamationHorsDelaiEstCloseAussitot() throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    valider(seance.id(), seance.president()).andExpect(status().isOk());
    SessionUtilisateur scolarite = session(avecRole("rec@dlb.test", "RECLAMATION_TRAITER",
        "PV_GENERER"));
    Long ia = bruno.get("inscriptionAnnuelleId").asLong();
    reclamer(seance.id(), scolarite, ia, null)
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("RECLAMATION_INVALIDE"));
    pvSigne(seance);
    publier(seance.id(), scolarite).andExpect(status().isOk());
    // Publication datée d'il y a longtemps : le délai est dépassé
    em.flush();
    em.createNativeQuery("update deliberation set date_publication = date '2020-01-01' "
        + "where id = " + seance.id()).executeUpdate();
    em.clear();

    reclamer(seance.id(), scolarite, ia, null)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.statut").value("HORS_DELAI"))
        .andExpect(jsonPath("$.issue").isNotEmpty())
        .andExpect(jsonPath("$.ec").doesNotExist());
    reclamer(seance.id(), session(avecRole("x@dlb.test", "DOSSIER_CONSULTER")), ia, null)
        .andExpect(status().isForbidden());
  }

  // --- Procès-verbaux (M8, lot 1) ---

  @Test
  void lePvSeSigneEnSeanceParLePresidentEtSeRegenereQuandLesResultatsChangent()
      throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    String pvs = "/api/v1/deliberations/" + seance.id() + "/proces-verbaux";

    // Pendant la séance : un PV signable, numéroté à la première génération
    mockMvc.perform(post(pvs).with(jeton(consultant))).andExpect(status().isForbidden());
    JsonNode v1 = lireJson(mockMvc.perform(post(pvs).with(jeton(seance.president())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numero").value(org.hamcrest.Matchers.matchesPattern(
            "DLB-PV-\\d{4}-0001")))
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.projet").value(false))
        .andExpect(jsonPath("$.generePar").value("Paule Exemple")));

    // Seul le président signe, une seule fois
    SessionUtilisateur scolarite = session(avecRole("pv@dlb.test", "PV_GENERER"));
    signer(v1, scolarite).andExpect(status().isForbidden());
    signer(v1, seance.membre()).andExpect(status().isForbidden());
    signer(v1, seance.president())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.signePar").value("Paule Exemple"))
        .andExpect(jsonPath("$.dateSignature").isNotEmpty());
    signer(v1, seance.president())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PV_NON_SIGNABLE"));
    mockMvc.perform(post(pvs).with(jeton(scolarite)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PV_DEJA_SIGNE"));

    // Une décision du jury change les résultats : nouvelle version, même numéro
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    signer(v1, seance.president()).andExpect(status().isUnprocessableEntity());
    JsonNode v2 = lireJson(mockMvc.perform(post(pvs).with(jeton(scolarite)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numero").value(v1.get("numero").asText()))
        .andExpect(jsonPath("$.version").value(2)));

    // Après la clôture, la version 2 est dépassée ; la version 3 se signe
    valider(seance.id(), seance.president()).andExpect(status().isOk());
    signer(v2, seance.president())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PV_NON_SIGNABLE"));
    JsonNode pv = lireJson(mockMvc.perform(post(pvs).with(jeton(seance.president())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.version").value(3))
        .andExpect(jsonPath("$.projet").value(false)));
    signer(v2, seance.president()).andExpect(status().isUnprocessableEntity());
    signer(pv, seance.president()).andExpect(status().isOk());
    // Publier ne change pas le PV : une nouvelle version reste refusée
    publier(seance.id(), seance.president()).andExpect(status().isOk());
    mockMvc.perform(post(pvs).with(jeton(scolarite)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PV_DEJA_SIGNE"));
    // Les versions restent consultables, et le fichier correspond à son empreinte
    mockMvc.perform(get(pvs).with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3))
        .andExpect(jsonPath("$[0].version").value(3))
        .andExpect(jsonPath("$[0].signePar").value("Paule Exemple"))
        .andExpect(jsonPath("$[1].dateSignature").doesNotExist())
        .andExpect(jsonPath("$[2].signePar").value("Paule Exemple"));
    mockMvc.perform(get(pvs).with(jeton(session(avecRole("autre@dlb.test", "AUDIT_CONSULTER")))))
        .andExpect(status().isForbidden());
    byte[] pdf = mockMvc.perform(get("/api/v1/proces-verbaux/" + v1.get("id").asLong()
            + "/fichier").with(jeton(consultant)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andReturn().getResponse().getContentAsByteArray();
    assertThat(java.util.HexFormat.of().formatHex(java.security.MessageDigest
        .getInstance("SHA-256").digest(pdf))).isEqualTo(v1.get("empreinteSha256").asText());
    assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII))
        .isEqualTo("%PDF-");

    // Un fichier modifié sur le disque est détecté
    ContexteEcole.definir(ecole);
    String chemin = em.find(com.delibera.documents.domaine.ProcesVerbal.class,
        v1.get("id").asLong()).getCheminFichier();
    java.nio.file.Path fichier = documents.dossier().resolve(chemin);
    java.nio.file.Files.write(fichier, new byte[] {'%', 'P', 'D', 'F', '-', '0'});
    mockMvc.perform(get("/api/v1/proces-verbaux/" + v1.get("id").asLong() + "/fichier")
            .with(jeton(consultant)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PV_ALTERE"));
    mockMvc.perform(get("/api/v1/proces-verbaux/999999/fichier").with(jeton(consultant)))
        .andExpect(status().isNotFound());

    ContexteEcole.definir(ecole);
    assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "ProcesVerbal", pv.get("id").asLong(), "PV_"))
        .extracting(JournalAudit::getAction).containsExactly("PV_SIGNE", "PV_GENERE");
  }

  @Test
  void unPvSigneSeRegenereApresUneReouverture() throws Exception {
    // La publication a demandé le PV signé, version 1 (décision 0046)
    Seance seance = clotureeEtPubliee();
    String pvs = "/api/v1/deliberations/" + seance.id() + "/proces-verbaux";
    JsonNode v1 = lireJson(mockMvc.perform(get(pvs).with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].version").value(1))
        .andExpect(jsonPath("$[0].dateSignature").isNotEmpty())).get(0);

    SessionUtilisateur scolarite = session(avecRole("rec@dlb.test", "RECLAMATION_TRAITER"));
    JsonNode alice = situation(seance.id(), "ETU-0001");
    Long reclamation = lireId(reclamer(seance.id(), scolarite,
            alice.get("inscriptionAnnuelleId").asLong(), null)
        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    mockMvc.perform(post("/api/v1/reclamations/" + reclamation + "/demande-reouverture")
            .with(jeton(scolarite)).contentType(MediaType.APPLICATION_JSON)
            .content("{\"motif\":\"Vérification\"}"))
        .andExpect(status().isOk());
    rouvrir(seance.id(), seance.president(), reclamation).andExpect(status().isOk());

    // Délibération rouverte : un projet, qui ne se signe pas
    JsonNode projet = lireJson(mockMvc.perform(post(pvs).with(jeton(seance.president())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numero").value(v1.get("numero").asText()))
        .andExpect(jsonPath("$.version").value(2))
        .andExpect(jsonPath("$.projet").value(true)));
    signer(projet, seance.president())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("PV_NON_SIGNABLE"));

    // Après la nouvelle clôture, la version 3 se signe
    valider(seance.id(), seance.president()).andExpect(status().isOk());
    JsonNode v3 = lireJson(mockMvc.perform(post(pvs).with(jeton(seance.president())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.version").value(3))
        .andExpect(jsonPath("$.projet").value(false)));
    signer(v3, seance.president()).andExpect(status().isOk());
  }

  @Test
  void lesListesParDecisionSeGenerentApresLaClotureEnPdfEtEnXlsx() throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    String listes = "/api/v1/deliberations/" + seance.id() + "/listes";
    mockMvc.perform(get(listes).with(jeton(seance.president())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("LISTES_INDISPONIBLES"));
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    valider(seance.id(), seance.president()).andExpect(status().isOk());

    mockMvc.perform(get(listes).with(jeton(consultant))).andExpect(status().isForbidden());
    mockMvc.perform(get(listes).param("etat", "ADMIS_APRES_RATTRAPAGE")
            .with(jeton(seance.president())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("LISTE_INCONNUE"));
    mockMvc.perform(get(listes).param("format", "csv").with(jeton(seance.president())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("FORMAT_INCONNU"));

    // PDF de la liste des ajournés : Bruno, sans mention de la décision du jury
    byte[] pdf = mockMvc.perform(get(listes).param("etat", "AJOURNE")
            .with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andExpect(header().string("Content-Disposition",
            org.hamcrest.Matchers.containsString("listes-2026-2027-ING1-ajourne.pdf")))
        .andReturn().getResponse().getContentAsByteArray();
    try (org.apache.pdfbox.pdmodel.PDDocument document =
        org.apache.pdfbox.Loader.loadPDF(pdf)) {
      String texte = new org.apache.pdfbox.text.PDFTextStripper().getText(document)
          .replaceAll("\\s+", " ");
      assertThat(texte).contains("Liste des ajournés", "ETU-0002", "(PV non signé)")
          .doesNotContain("Insuffisant", "ETU-0001");
    }

    // Après la signature du PV, les listes y renvoient ; toutes les listes en XLSX
    JsonNode pv = lireJson(mockMvc.perform(post("/api/v1/deliberations/" + seance.id()
        + "/proces-verbaux").with(jeton(seance.president()))).andExpect(status().isCreated()));
    signer(pv, seance.president()).andExpect(status().isOk());
    byte[] xlsx = mockMvc.perform(get(listes).param("format", "xlsx")
            .with(jeton(seance.president())))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsByteArray();
    try (org.dhatim.fastexcel.reader.ReadableWorkbook classeur =
        new org.dhatim.fastexcel.reader.ReadableWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
      List<org.dhatim.fastexcel.reader.Sheet> feuilles = classeur.getSheets().toList();
      assertThat(feuilles).extracting(org.dhatim.fastexcel.reader.Sheet::getName)
          .containsExactly("Admis", "Admis sous condition", "Ajournés", "Bloqués pour dette");
      List<org.dhatim.fastexcel.reader.Row> ajournes = feuilles.get(2).read();
      assertThat(ajournes.get(1).getCellText(0))
          .endsWith("(PV n° " + pv.get("numero").asText() + ", version 1)");
      assertThat(ajournes).extracting(r -> r.getCellText(1)).contains("ETU-0002");
      assertThat(feuilles.get(0).read()).extracting(r -> r.getCellText(1))
          .doesNotContain("ETU-0002");
    }

    ContexteEcole.definir(ecole);
    assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "Deliberation", seance.id(), "LISTES_"))
        .extracting(JournalAudit::getResume)
        .containsExactly("Listes par décision (XLSX)", "Liste AJOURNE (PDF)");
  }

  @Test
  void leReleveDeSituationEstProvisoireAvantLaClotureEtNeMontreNiMotifNiOption()
      throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    Long id = bruno.get("id").asLong();

    assertThat(releve(id, null, consultant)).contains("Relevé de situation",
        "SITUATION PROVISOIRE", "PV non signé", "Total de l'année",
        "seul le PV signé fait foi");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE",
            "Motif confidentiel du jury", bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    valider(seance.id(), seance.president()).andExpect(status().isOk());

    String texte = releve(id, null, seance.membre());
    assertThat(texte).contains("Exemple Bruno", "ETU-0002", "Ajourné le",
        "Partielle (EC capitalisés)")
        .doesNotContain("SITUATION PROVISOIRE", "Motif confidentiel du jury");
    mockMvc.perform(get("/api/v1/situations/" + id + "/releve").param("version", "9")
            .with(jeton(consultant)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/situations/" + id + "/releve")
            .with(jeton(session(avecRole("x@dlb.test", "AUDIT_CONSULTER")))))
        .andExpect(status().isForbidden());
  }

  @Test
  void lesStatistiquesSontProvisoiresEnSeanceEtLExportNeDonneLesDecisionsQuAvecLeDossier()
      throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    SessionUtilisateur statisticien = session(avecRole("stats@dlb.test", "STATS_CONSULTER"));

    String json = mockMvc.perform(get("/api/v1/statistiques").with(jeton(statisticien)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.provisoire").value(true))
        .andExpect(jsonPath("$.parNiveau[0].deliberationId").value(seance.id()))
        .andExpect(jsonPath("$.parNiveau[0].niveau").value("ING1"))
        .andExpect(jsonPath("$.synthese.effectif").isNumber())
        .andReturn().getResponse().getContentAsString();
    assertThat(json).doesNotContain("ETU-0002");
    // Le président a STATS_CONSULTER par sa qualité ; sans la permission : 403
    mockMvc.perform(get("/api/v1/statistiques").with(jeton(seance.president())))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/statistiques")
            .with(jeton(session(avecRole("y@dlb.test", "AUDIT_CONSULTER")))))
        .andExpect(status().isForbidden());

    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE",
            "Motif du jury", bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    // Onglets « UE et rattrapage » et « Décisions du jury » (décision 0031), sans nom
    String rattrapage = mockMvc.perform(get("/api/v1/statistiques/rattrapage")
            .with(jeton(statisticien)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.provisoire").value(true))
        .andExpect(jsonPath("$.situationsNonRenseignees").value(0))
        .andExpect(jsonPath("$.etudiantsAuRattrapage").value(0))
        .andExpect(jsonPath("$.ues[0].code").isNotEmpty())
        .andReturn().getResponse().getContentAsString();
    String jury = mockMvc.perform(get("/api/v1/statistiques/jury").with(jeton(statisticien)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.casADeliberer").value(1))
        .andExpect(jsonPath("$.casParNiveau[0].repartition.AJOURNE").value(1))
        .andExpect(jsonPath("$.deliberations[0].president").value("Paule Exemple"))
        .andExpect(jsonPath("$.deliberations[0].casExamines").value(1))
        .andReturn().getResponse().getContentAsString();
    assertThat(rattrapage + jury).doesNotContain("ETU-0002", "Motif du jury");
    mockMvc.perform(get("/api/v1/statistiques/jury")
            .with(jeton(session(avecRole("z@dlb.test", "AUDIT_CONSULTER")))))
        .andExpect(status().isForbidden());
    assertThat(feuilles(statisticien)).containsExactly("Synthèse", "Par niveau", "Par filière");
    assertThat(feuilles(seance.president())).containsExactly("Synthèse", "Par niveau",
        "Par filière", "Décisions du jury");
  }

  /** Noms des feuilles de l'export des statistiques. */
  private List<String> feuilles(SessionUtilisateur session) throws Exception {
    byte[] xlsx = mockMvc.perform(get("/api/v1/statistiques/export").with(jeton(session)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition",
            org.hamcrest.Matchers.containsString("statistiques.xlsx")))
        .andReturn().getResponse().getContentAsByteArray();
    try (org.dhatim.fastexcel.reader.ReadableWorkbook classeur =
        new org.dhatim.fastexcel.reader.ReadableWorkbook(new java.io.ByteArrayInputStream(xlsx))) {
      return classeur.getSheets().map(org.dhatim.fastexcel.reader.Sheet::getName).toList();
    }
  }

  /** Texte du relevé de situation, espaces normalisés. */
  private String releve(Long situationId, Integer version, SessionUtilisateur session)
      throws Exception {
    var requete = get("/api/v1/situations/" + situationId + "/releve").with(jeton(session));
    if (version != null) {
      requete = requete.param("version", version.toString());
    }
    byte[] pdf = mockMvc.perform(requete)
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "application/pdf"))
        .andReturn().getResponse().getContentAsByteArray();
    try (org.apache.pdfbox.pdmodel.PDDocument document =
        org.apache.pdfbox.Loader.loadPDF(pdf)) {
      return new org.apache.pdfbox.text.PDFTextStripper().getText(document)
          .replaceAll("\\s+", " ");
    }
  }

  private ResultActions signer(JsonNode pv, SessionUtilisateur session) throws Exception {
    return mockMvc.perform(post("/api/v1/proces-verbaux/" + pv.get("id").asLong()
        + "/signature").with(jeton(session)));
  }

  /** Délibération clôturée (Bruno ajourné par le jury) puis publiée. */
  @Test
  void lePortailMontreLesResultatsPubliesEtRecoitLesReclamationsDeLEtudiant() throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    RequestPostProcessor alice = jetonEtudiant("ETU-0001");
    // Avant la publication, rien n'est visible
    mockMvc.perform(get("/api/v1/etudiant/parcours").with(alice))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].annee").value("2026-2027"))
        .andExpect(jsonPath("$[0].publication").value("NON_PUBLIE"))
        .andExpect(jsonPath("$[0].resultat").doesNotExist());
    Long situationAlice = situation(seance.id(), "ETU-0001").get("id").asLong();
    mockMvc.perform(get("/api/v1/etudiant/situations/" + situationAlice + "/releve").with(alice))
        .andExpect(status().isNotFound());

    // Clôture et publication
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    valider(seance.id(), seance.president()).andExpect(status().isOk());
    pvSigne(seance);
    publier(seance.id(), seance.president()).andExpect(status().isOk());

    JsonNode parcours = lireJson(mockMvc.perform(get("/api/v1/etudiant/parcours").with(alice))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].publication").value("PUBLIE"))
        .andExpect(jsonPath("$[0].resultat.etat").value("ADMIS"))
        .andExpect(jsonPath("$[0].resultat.creditsAnnuels").value(7))
        .andExpect(jsonPath("$[0].resultat.reclamationPossible").value(true))
        .andExpect(jsonPath("$[0].resultat.ecs.length()").value(2)));
    JsonNode resultat = parcours.get(0).get("resultat");
    mockMvc.perform(get("/api/v1/etudiant/situations/" + resultat.get("situationId").asLong()
            + "/releve").with(alice))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE));
    mockMvc.perform(get("/api/v1/etudiant/dettes").with(alice))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
    // La situation d'un autre étudiant est introuvable
    mockMvc.perform(get("/api/v1/etudiant/situations/" + bruno.get("id").asLong() + "/releve")
            .with(alice))
        .andExpect(status().isNotFound());
    mockMvc.perform(post("/api/v1/etudiant/reclamations").with(alice)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"situationId\":" + bruno.get("id").asLong()
                + ",\"objet\":\"Décision\",\"motif\":\"Erreur\"}"))
        .andExpect(status().isNotFound());

    // Réclamation déposée par l'étudiant : les gestionnaires du niveau sont prévenus
    SessionUtilisateur traitement = session(avecRole("reclam@dlb.test", "RECLAMATION_TRAITER"));
    long ec = resultat.get("ecs").get(1).get("resultatEcId").asLong();
    mockMvc.perform(post("/api/v1/etudiant/reclamations").with(alice)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"situationId\":" + resultat.get("situationId").asLong()
                + ",\"resultatEcId\":" + ec
                + ",\"objet\":\"Note mal reportée\",\"motif\":\"Ma copie porte 14\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.numero").value("REC-2026-2027-0001"))
        .andExpect(jsonPath("$.statut").value("RECUE"))
        .andExpect(jsonPath("$.niveau").value("ING1"))
        .andExpect(jsonPath("$.ec").value(resultat.get("ecs").get(1).get("code").asText()));
    mockMvc.perform(get("/api/v1/etudiant/reclamations").with(alice))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].objet").value("Note mal reportée"));
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/reclamations")
            .with(jeton(traitement)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].deposeeParEtudiant").value(true))
        .andExpect(jsonPath("$[0].enregistreePar").doesNotExist());
    mockMvc.perform(get("/api/v1/notifications").with(jeton(traitement)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].titre").value("Réclamation déposée par un étudiant"));
    // Le jeton étudiant ne sert pas sur les routes du personnel
    mockMvc.perform(get("/api/v1/deliberations/" + seance.id() + "/reclamations").with(alice))
        .andExpect(status().isForbidden());
  }

  /** Compte et session étudiants enregistrés directement, et leur jeton (décision 0048). */
  private RequestPostProcessor jetonEtudiant(String matricule) {
    ContexteEcole.definir(ecole);
    Long etudiantId = em.createQuery("select e.id from Etudiant e where e.matricule = :m",
        Long.class).setParameter("m", matricule).getSingleResult();
    com.delibera.portail.domaine.CompteEtudiant compte =
        new com.delibera.portail.domaine.CompteEtudiant(etudiantId);
    persister(compte);
    em.flush();
    com.delibera.portail.domaine.SessionEtudiant session =
        new com.delibera.portail.domaine.SessionEtudiant(compte.getId(), ecole,
            "%064d".formatted(compte.getId() + 900_000), LocalDateTime.now(ZoneOffset.UTC));
    persister(session);
    em.flush();
    return jwt().jwt(j -> j
        .subject(com.delibera.securite.service.SessionsEtudiants.PREFIXE_SUJET + compte.getId())
        .claim(com.delibera.securite.service.SessionsEtudiants.CLAIM_TYPE,
            com.delibera.securite.service.SessionsEtudiants.TYPE)
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, ecole)
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }

  private Seance clotureeEtPubliee() throws Exception {
    reglePour("GI");
    Seance seance = seanceOuverte();
    JsonNode bruno = situation(seance.id(), "ETU-0002");
    statuer(bruno.get("propositionId").asLong(), seance.membre(), "AJOURNE", "Insuffisant",
            bruno.get("verrou").asInt())
        .andExpect(status().isOk());
    valider(seance.id(), seance.president())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.acquisEnregistres").value(3));
    pvSigne(seance);
    publier(seance.id(), seance.president()).andExpect(status().isOk());
    return seance;
  }

  private ResultActions reclamer(Long id, SessionUtilisateur session, Long inscriptionId,
      Long resultatEcId) throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/reclamations")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"inscriptionAnnuelleId\":" + inscriptionId + ",\"resultatEcId\":"
            + resultatEcId + ",\"objet\":\"Note mal reportée\",\"motif\":\"Copie à 12\"}"));
  }

  private ResultActions rouvrir(Long id, SessionUtilisateur session, Long reclamationId)
      throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/reouverture")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"reclamationId\":" + reclamationId + ",\"motif\":\"Erreur confirmée\"}"));
  }

  private ResultActions cloturerReclamation(Long reclamationId, SessionUtilisateur session,
      String statut) throws Exception {
    return mockMvc.perform(post("/api/v1/reclamations/" + reclamationId + "/cloture")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"statut\":\"" + statut + "\",\"issue\":\"Traitée\"}"));
  }

  private ResultActions recalculer(Long situationId, SessionUtilisateur session, int verrou)
      throws Exception {
    return mockMvc.perform(post("/api/v1/situations/" + situationId + "/recalcul")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"motif\":\"Note corrigée réimportée\",\"verrou\":" + verrou + "}"));
  }

  /** Import d'une note corrigée : la note active est remplacée (M5). */
  private void corrigerNote(String matricule, String codeEC, String valeur) {
    ContexteEcole.definir(ecole);
    Note ancienne = em.createQuery("""
        select n from Note n
        where n.active = true
          and n.inscriptionPedagogique.inscriptionAnnuelle.etudiant.matricule = :matricule
          and n.inscriptionPedagogique.enseignement.ec.codeEC = :code""", Note.class)
        .setParameter("matricule", matricule).setParameter("code", codeEC).getSingleResult();
    Note nouvelle = new Note(ancienne.getInscriptionPedagogique(), ancienne.getEvaluation(),
        new BigDecimal(valeur), StatutNote.PRESENT, OrigineNote.IMPORT,
        LocalDateTime.of(2027, 3, 1, 10, 0), null);
    ancienne.remplacerPar(nouvelle);
    em.flush();
    persister(nouvelle);
    em.flush();
  }

  private Long inscriptionPedagogique(String matricule, String codeEC) {
    ContexteEcole.definir(ecole);
    return em.createQuery("""
        select ip.id from InscriptionPedagogique ip
        where ip.inscriptionAnnuelle.etudiant.matricule = :matricule
          and ip.enseignement.ec.codeEC = :code""", Long.class)
        .setParameter("matricule", matricule).setParameter("code", codeEC).getSingleResult();
  }

  private ResultActions saisirRattrapage(Long id, SessionUtilisateur session, String corps)
      throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/rattrapage/notes")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"notes\":[" + corps + "]}"));
  }

  private static String noteRat(Long inscriptionPedagogiqueId, String valeur) {
    return "{\"inscriptionPedagogiqueId\":" + inscriptionPedagogiqueId + ",\"valeur\":"
        + valeur + ",\"statut\":\"PRESENT\"}";
  }

  private ResultActions valider(Long id, SessionUtilisateur session) throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/validation")
        .with(jeton(session)));
  }

  /** Génère le PV de la délibération clôturée et le fait signer par le président (0046). */
  private void pvSigne(Seance seance) throws Exception {
    JsonNode pv = lireJson(mockMvc.perform(post("/api/v1/deliberations/" + seance.id()
            + "/proces-verbaux").with(jeton(seance.president())))
        .andExpect(status().isCreated()));
    signer(pv, seance.president()).andExpect(status().isOk());
  }

  private ResultActions publier(Long id, SessionUtilisateur session) throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/publication")
        .with(jeton(session)));
  }

  private long acquisDeLaDeliberation() {
    ContexteEcole.definir(ecole);
    return em.createQuery("select count(a) from AcquisEC a where a.origine = :origine",
        Long.class).setParameter("origine", OrigineAcquis.DELIBERATION).getSingleResult();
  }

  /** Règle de passage pour une autre filière (Chloé est en GI). */
  private void reglePour(String filiere) {
    ContexteEcole.definir(ecole);
    Filiere f = em.createQuery("select f from Filiere f where f.code = :code", Filiere.class)
        .setParameter("code", filiere).getSingleResult();
    ReglePassage r = new ReglePassage("ING1-" + filiere, "Passage ING1 " + filiere, ing1, f,
        null, LocalDate.of(2026, 10, 1), OperateurLogique.ET, List.of(new ConditionRegle(1,
            VariableRegle.CREDITS_ANNUELS, OperateurComparaison.SUP_EGAL, BigDecimal.valueOf(7),
            false, null, null, null)));
    r.activer(LocalDateTime.of(2026, 10, 1, 8, 0));
    persister(r);
    em.flush();
  }

  // --- Séance ---

  /** Délibération pré-délibérée, jury constitué, séance ouverte. */
  private record Seance(Long id, SessionUtilisateur president, SessionUtilisateur membre,
      SessionUtilisateur administrateur, SessionUtilisateur consultantJury) {}

  private Seance seanceOuverte() throws Exception {
    Long id = lireId(creer(gestionnaire).andReturn().getResponse().getContentAsString());
    lancer(id, gestionnaire).andExpect(status().isOk());
    SessionUtilisateur president = session(sansRole("president@dlb.test", "Paule"));
    SessionUtilisateur membre = session(sansRole("membre@dlb.test", "Marc"));
    SessionUtilisateur administrateur = session(avecRole("admin@dlb.test", "JURY_CONSTITUER"));
    constituer(id, administrateur, idDe(president), idDe(membre)).andExpect(status().isOk());
    mockMvc.perform(post("/api/v1/deliberations/" + id + "/seance").with(jeton(president)))
        .andExpect(status().isOk());
    return new Seance(id, president, membre, administrateur, consultant);
  }

  private JsonNode situation(Long deliberationId, String matricule) throws Exception {
    JsonNode liste = lireJson(mockMvc.perform(get("/api/v1/deliberations/" + deliberationId
        + "/situations").with(jeton(gestionnaire))).andExpect(status().isOk()));
    for (JsonNode s : liste) {
      if (s.get("matricule").asText().equals(matricule)) {
        return s;
      }
    }
    throw new AssertionError("Pas de situation pour " + matricule);
  }

  private static JsonNode ecVue(JsonNode dossier, String code) {
    for (JsonNode ue : dossier.get("ues")) {
      for (JsonNode ec : ue.get("ecs")) {
        if (ec.get("code").asText().equals(code)) {
          return ec;
        }
      }
    }
    throw new AssertionError("Pas d'EC " + code);
  }

  private static Long ecDe(JsonNode dossier, String code) {
    return ecVue(dossier, code).get("resultatEcId").asLong();
  }

  private ResultActions relever(Long resultatEcId, SessionUtilisateur session, String note,
      String motif, int verrou) throws Exception {
    return mockMvc.perform(post("/api/v1/resultats-ec/" + resultatEcId + "/relevement")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"nouvelleNote\":" + note + ",\"motif\":\"" + motif
            + "\",\"verrou\":" + verrou + "}"));
  }

  private ResultActions statuer(Long propositionId, SessionUtilisateur session, String etat,
      String motif, int verrou) throws Exception {
    return mockMvc.perform(post("/api/v1/propositions/" + propositionId + "/decision")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"etat\":\"" + etat + "\",\"motif\":\"" + motif
            + "\",\"verrou\":" + verrou + "}"));
  }

  private ResultActions confirmer(Long deliberationId, SessionUtilisateur session, String motif,
      Long... propositionIds) throws Exception {
    StringBuilder ids = new StringBuilder();
    for (Long p : propositionIds) {
      ids.append(ids.isEmpty() ? "" : ",").append(p);
    }
    return mockMvc.perform(post("/api/v1/deliberations/" + deliberationId + "/decisions")
        .with(jeton(session)).contentType(MediaType.APPLICATION_JSON)
        .content("{\"propositionIds\":[" + ids + "],\"motif\":\"" + motif + "\"}"));
  }

  private JsonNode lireJson(ResultActions resultat) throws Exception {
    return json.readTree(resultat.andReturn().getResponse().getContentAsString(
        StandardCharsets.UTF_8));
  }

  // --- Requêtes ---

  private ResultActions creer(SessionUtilisateur session) throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations").with(jeton(session))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"anneeId\":" + annee.getId() + ",\"niveauId\":" + ing1.getId() + "}"));
  }

  private ResultActions lancer(Long id, SessionUtilisateur session) throws Exception {
    return mockMvc.perform(post("/api/v1/deliberations/" + id + "/pre-deliberation")
        .with(jeton(session)));
  }

  private ResultActions constituer(Long id, SessionUtilisateur session, Long presidentId,
      Long... membreIds) throws Exception {
    StringBuilder membres = new StringBuilder();
    for (Long m : membreIds) {
      membres.append(membres.isEmpty() ? "" : ",").append(m);
    }
    return mockMvc.perform(put("/api/v1/deliberations/" + id + "/jury").with(jeton(session))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"presidentId\":" + presidentId + ",\"membreIds\":[" + membres + "]}"));
  }

  private static Long idDe(SessionUtilisateur session) {
    return session.getUtilisateur().getId();
  }

  private static Long lireId(String json) {
    int debut = json.indexOf("\"id\":") + 5;
    int fin = json.indexOf(',', debut);
    return Long.parseLong(json.substring(debut, fin).trim());
  }

  // --- Données fictives ---

  private static DefinitionTypeEvaluation sn() {
    return new DefinitionTypeEvaluation(NatureEvaluation.SN, "SN", new BigDecimal("100"));
  }

  private static DefinitionTypeEvaluation rat() {
    return new DefinitionTypeEvaluation(NatureEvaluation.RAT, "Rattrapage",
        new BigDecimal("100"));
  }

  private void inscrire(String matricule, String prenom, Filiere filiere, MaquetteUE maquette,
      SessionEvaluation session, String... notes) {
    Etudiant etudiant = persister(new Etudiant(matricule, "Exemple", prenom, null));
    InscriptionAnnuelle ia = persister(new InscriptionAnnuelle(etudiant, annee,
        new Placement(ing1, filiere, null, null), StatutInscription.NOUVEAU, null, null));
    for (int i = 0; i < notes.length; i++) {
      Enseignement e = maquette.getEnseignements().get(i);
      InscriptionPedagogique ip = persister(new InscriptionPedagogique(ia, e,
          MotifInscriptionEC.NORMAL, null));
      Evaluation ev = persister(new Evaluation(e.getTypesEvaluation().getFirst(), session,
          "SN " + e.getEc().getCodeEC() + " " + matricule, null));
      persister(new Note(ip, ev, new BigDecimal(notes[i]), StatutNote.PRESENT,
          OrigineNote.IMPORT, LocalDateTime.of(2027, 1, 25, 10, 0), null));
    }
  }

  private Utilisateur avecRole(String courriel, String... codes) {
    Role role = new Role("ROLE_" + courriel.hashCode(), "Rôle de test", ecole);
    for (String code : codes) {
      role.accorder(permissions.findByCode(code).orElseThrow());
    }
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Pré", "Nom", ecole);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateur;
  }

  private Utilisateur sansRole(String courriel, String prenom) {
    return new Utilisateur(courriel, prenom, "Exemple", ecole);
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    Utilisateur enregistre = utilisateurs.save(utilisateur);
    return sessions.save(new SessionUtilisateur(enregistre,
        "%064d".formatted(enregistre.getId()), LocalDateTime.now(ZoneOffset.UTC), null, null));
  }

  private static RequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> j
        .subject(utilisateur.getId().toString())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, utilisateur.getEcoleId())
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }

  private <T> T persister(T entite) {
    em.persist(entite);
    return entite;
  }
}
