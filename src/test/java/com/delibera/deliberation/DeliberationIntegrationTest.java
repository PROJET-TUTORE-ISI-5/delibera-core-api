package com.delibera.deliberation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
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
  private CourrielRepository courriels;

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
    EC algo = persister(new EC("EC-ALGO1", "Algorithmique"));
    EC prog = persister(new EC("EC-PROG1", "Programmation"));
    MaquetteUE maquette = persister(new MaquetteUE(persister(new UE("UE-INF1",
        "Informatique 1")), ing1, s1, true, List.of(tc), List.of(), List.of(
            new DefinitionEnseignement(algo, 4, List.of(sn())),
            new DefinitionEnseignement(prog, 3, List.of(sn())))));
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
        "DOSSIER_CONSULTER"));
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
  void laPreDeliberationFigeLesReglesEtEnregistreLesSituations() throws Exception {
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
        .andExpect(jsonPath("$.datePreDeliberation").isNotEmpty());
    mockMvc.perform(get("/api/v1/deliberations/" + id + "/situations").with(jeton(consultant))
            .param("etat", "A_DELIBERER"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].matricule", contains("ETU-0002")))
        .andExpect(jsonPath("$[0].explication")
            .value("crédits annuels 4 < 7 ; seuil limite 4 ; règle ING1-TC version 1"));

    // Quand la règle est archivée puis la pré-délibération relancée (T09)
    regle.archiver();
    em.flush();
    lancer(id, gestionnaire)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.situations").value(2))
        .andExpect(jsonPath("$.figee").value(false));
    em.flush();
    em.clear();

    // Alors la règle figée s'applique toujours, et chaque situation a une version 2
    ContexteEcole.executerPour(ecole, () -> {
      assertThat(situations.enVigueur(id))
          .extracting(s -> s.getInscriptionAnnuelle().getEtudiant().getMatricule(),
              SituationAcademique::getNumeroVersion,
              s -> s.getProposition().getRegle().getCode())
          .containsExactlyInAnyOrder(tuple("ETU-0001", 2, "ING1-TC"),
              tuple("ETU-0002", 2, "ING1-TC"));
      assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
              "Deliberation", id, ""))
          .extracting(JournalAudit::getAction)
          .containsExactly("PRE_DELIBERATION", "PRE_DELIBERATION", "DELIBERATION_CREEE");
      return null;
    });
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
