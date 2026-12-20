package com.delibera.importation;

import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.repository.AcquisECRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.service.ReferentielService;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lots 3 et 4 de M5 de bout en bout : import de la maquette (UE et EC ajoutés au catalogue, UE
 * programmées), des inscriptions aux enseignements (V15), puis des notes de la session normale
 * et du rattrapage (V16, V17), sans jamais écraser une note. Données fictives.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class MaquetteImportIntegrationTest {

  /**
   * UE-INF1 (ING1, S1) : deux EC ; UE-MAT2 (ING2, S2) : un EC avec rattrapage (ligne 7) ;
   * UE-ERR : pourcentages faux.
   */
  private static final String MAQUETTE = """
      semestre;niveau;filiere;specialite;code_ue;libelle_ue;code_ec;libelle_ec;credits;\
      type_evaluation;pourcentage
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-ALGO1;Algorithmique;4;CC;40
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-ALGO1;Algorithmique;4;SN;60
      S1;ING1;TC;;UE-INF1;Informatique 1;EC-PROG1;Programmation;3;SN;100
      2;ING2;TC;;UE-MAT2;Mathématiques 2;EC-ANA2;Analyse 2;5;SN;100
      S1;ING1;TC;;UE-ERR;Erreur;EC-ERR;Erreur;2;SN;90
      S2;ING2;TC;;UE-MAT2;Mathématiques 2;EC-ANA2;Analyse 2;5;RAT;100
      """;

  private static final String ETUDIANTS = """
      matricule;nom;prenom;niveau;filiere;specialite;classe;statut;date_inscription
      ETU-0001;Exemple;Alice;ING1;TC;;;NOUVEAU;
      ETU-0002;Modele;Bruno;ING2;TC;;;PASSANT;
      """;

  private static final String INSCRIPTIONS = """
      matricule;code_ec;motif
      ETU-0001;EC-ALGO1;NORMAL
      ETU-0001;EC-PROG1;NORMAL
      ETU-0002;EC-ANA2;NORMAL
      ETU-0002;EC-ALGO1;DETTE
      ETU-0002;EC-PROG1;NORMAL
      """;

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private UtilisateurRepository utilisateurs;
  @Autowired
  private SessionUtilisateurRepository sessions;
  @Autowired
  private RoleRepository roles;
  @Autowired
  private PermissionRepository permissions;
  @Autowired
  private ReferentielService referentiel;
  @Autowired
  private InscriptionPedagogiqueRepository inscriptions;
  @Autowired
  private NoteRepository notesRepository;
  @Autowired
  private AcquisECRepository acquisRepository;
  @Autowired
  private JournalAuditRepository journal;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private Long annee;
  private SessionUtilisateur gestionnaire;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    annee = ContexteEcole.executerPour(sji, this::referentiel);
    gestionnaire = session(avecRole("gestion@sji.test", sji, "DONNEES_IMPORTER",
        "RATTRAPAGE_SAISIR", "NOTE_SAISIR"));
  }

  @Test
  void laMaquettePuisLesInscriptionsAuxEnseignementsSontImportees() throws Exception {
    // Étant donné l'aperçu de la maquette : seule l'UE aux pourcentages faux est en anomalie
    Long maquette = lireId(televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(6))
        .andExpect(jsonPath("$.anomalies[0].code").value("POURCENTAGES_INVALIDES"))
        .andReturn().getResponse().getContentAsString());

    // Quand le gestionnaire valide
    valider(maquette)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(5))
        .andExpect(jsonPath("$.enAnomalie").value(1));

    // Alors les deux UE sont programmées, avec leurs enseignements
    ContexteEcole.executerPour(sji, () -> {
      assertThat(referentiel.maquettes(annee))
          .extracting(m -> m.getUe().getCodeUE(), m -> m.getNiveau().getCode(),
              m -> m.getSemestre().getLibelle(), MaquetteUE::getCredits)
          .containsExactlyInAnyOrder(tuple("UE-INF1", "ING1", "S1", 7),
              tuple("UE-MAT2", "ING2", "S2", 5));
      assertThat(referentiel.ecs()).extracting("codeEC")
          .containsExactlyInAnyOrder("EC-ALGO1", "EC-PROG1", "EC-ANA2");
      return null;
    });

    // Et, les étudiants inscrits, leurs inscriptions aux enseignements s'importent
    valider(lireId(televerser("ETUDIANTS_INSCRIPTIONS", "etudiants.csv", ETUDIANTS)
        .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    Long pedagogiques = lireId(televerser("INSCRIPTIONS_PEDAGOGIQUES", "inscriptions.csv",
        INSCRIPTIONS)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(6))
        .andExpect(jsonPath("$.anomalies[0].code").value("ENSEIGNEMENT_INTROUVABLE"))
        .andReturn().getResponse().getContentAsString());
    valider(pedagogiques)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(4));
    ContexteEcole.executerPour(sji, () -> {
      assertThat(inscriptions.findAll())
          .extracting(i -> i.getInscriptionAnnuelle().getEtudiant().getMatricule(),
              i -> i.getEnseignement().getEc().getCodeEC(), InscriptionPedagogique::getMotif,
              InscriptionPedagogique::getImportId)
          .containsExactlyInAnyOrder(
              tuple("ETU-0001", "EC-ALGO1", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0001", "EC-PROG1", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0002", "EC-ANA2", MotifInscriptionEC.NORMAL, pedagogiques),
              tuple("ETU-0002", "EC-ALGO1", MotifInscriptionEC.DETTE, pedagogiques));
      return null;
    });

    // Et un second import des mêmes inscriptions ne crée rien
    televerser("INSCRIPTIONS_PEDAGOGIQUES", "inscriptions.csv", INSCRIPTIONS)
        .andExpect(jsonPath("$.anomalies[?(@.code == 'INSCRIPTION_PEDAGOGIQUE_EXISTANTE')]"
            + ".ligne").value(contains(2, 3, 4, 5)));
  }

  @Test
  void uneUeDejaProgrammeeNEstPasReimportee() throws Exception {
    valider(lireId(televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    entityManager.flush();
    entityManager.clear();

    televerser("MAQUETTE", "maquette.csv", MAQUETTE)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies[?(@.code == 'MAQUETTE_EXISTANTE')].ligne")
            .value(contains(2, 3, 4, 5, 7)));

    ContexteEcole.executerPour(sji, () -> {
      assertThat(referentiel.maquettes(annee)).hasSize(2);
      return null;
    });
  }

  @Test
  void lesNotesSImportentEtUneCorrectionRemplaceLaNoteSansLEcraser() throws Exception {
    // Étant donné la maquette, les étudiants et leurs inscriptions aux enseignements
    for (String[] fichier : new String[][] {{"MAQUETTE", MAQUETTE},
        {"ETUDIANTS_INSCRIPTIONS", ETUDIANTS}, {"INSCRIPTIONS_PEDAGOGIQUES", INSCRIPTIONS}}) {
      valider(lireId(televerser(fichier[0], "fichier.csv", fichier[1])
          .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    }

    // Quand les notes de la session normale sont importées (ETU-0002 n'est pas inscrit à
    // EC-PROG1)
    Long notes = lireId(televerser("NOTES", "notes.csv", """
        matricule;code_ec;type_evaluation;evaluation;date_evaluation;note;statut
        ETU-0001;EC-ALGO1;CC;;;12.5;PRESENT
        ETU-0001;EC-ALGO1;SN;Examen S1;2027-01-20;;ABSENT
        ETU-0002;EC-ANA2;SN;;;15;PRESENT
        ETU-0002;EC-PROG1;SN;;;10;PRESENT
        """)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(5))
        .andExpect(jsonPath("$.anomalies[0].code").value("NON_INSCRIT_ENSEIGNEMENT"))
        .andReturn().getResponse().getContentAsString());
    valider(notes).andExpect(status().isOk()).andExpect(jsonPath("$.importees").value(3));

    // Et qu'une correction de la note de CC est importée, avec une note inchangée (ignorée)
    Long correction = lireId(televerser("NOTES", "correction.csv", """
        matricule;code_ec;type_evaluation;note;statut
        ETU-0001;EC-ALGO1;CC;14;PRESENT
        ETU-0002;EC-ANA2;SN;15.00;PRESENT
        """).andReturn().getResponse().getContentAsString());
    valider(correction).andExpect(status().isOk()).andExpect(jsonPath("$.importees").value(2));

    // Et que le rattrapage est importé (EC-ALGO1 n'en prévoit pas)
    Long rattrapage = lireId(televerser("NOTES_RATTRAPAGE", "rattrapage.csv", """
        matricule;code_ec;note;statut
        ETU-0002;EC-ANA2;11;PRESENT
        ETU-0001;EC-ALGO1;9;PRESENT
        """)
        .andExpect(jsonPath("$.anomalies[0].ligne").value(3))
        .andExpect(jsonPath("$.anomalies[0].code").value("TYPE_EVALUATION_ABSENT"))
        .andReturn().getResponse().getContentAsString());
    valider(rattrapage).andExpect(status().isOk()).andExpect(jsonPath("$.importees").value(1));
    entityManager.flush();
    entityManager.clear();

    // Alors l'ancienne note reste en base, inactive, désignée par la nouvelle
    ContexteEcole.executerPour(sji, () -> {
      List<Note> enregistrees = notesRepository.findAll();
      assertThat(enregistrees)
          .extracting(n -> n.getInscriptionPedagogique().getInscriptionAnnuelle().getEtudiant()
                  .getMatricule(),
              n -> n.getEvaluation().getLibelle(),
              n -> n.getEvaluation().getSessionEvaluation().getType(), Note::getValeur,
              Note::getStatut, Note::isActive)
          .containsExactlyInAnyOrder(
              tuple("ETU-0001", "CC", TypeSession.NORMALE, new BigDecimal("12.50"),
                  StatutNote.PRESENT, false),
              tuple("ETU-0001", "CC", TypeSession.NORMALE, new BigDecimal("14.00"),
                  StatutNote.PRESENT, true),
              tuple("ETU-0001", "Examen S1", TypeSession.NORMALE, null, StatutNote.ABSENT,
                  true),
              tuple("ETU-0002", "SN", TypeSession.NORMALE, new BigDecimal("15.00"),
                  StatutNote.PRESENT, true),
              tuple("ETU-0002", "RAT", TypeSession.RATTRAPAGE, new BigDecimal("11.00"),
                  StatutNote.PRESENT, true));
      Note corrigee = enregistrees.stream().filter(n -> n.isActive()
          && n.getImportId().equals(correction)).findFirst().orElseThrow();
      assertThat(corrigee.getNoteRemplacee().getImportId()).isEqualTo(notes);
      assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
          "Note", corrigee.getNoteRemplacee().getId(), "NOTE_REMPLACEE")).hasSize(1);
      return null;
    });
  }

  @Test
  void uneNoteSeSaisitALaMainSansEcraserLaNoteImportee() throws Exception {
    // Étant donné les notes importées (ETU-0001 absent à l'examen d'EC-ALGO1)
    for (String[] fichier : new String[][] {{"MAQUETTE", MAQUETTE},
        {"ETUDIANTS_INSCRIPTIONS", ETUDIANTS}, {"INSCRIPTIONS_PEDAGOGIQUES", INSCRIPTIONS},
        {"NOTES", """
            matricule;code_ec;type_evaluation;note;statut
            ETU-0001;EC-ALGO1;SN;;ABSENT
            """}}) {
      valider(lireId(televerser(fichier[0], "fichier.csv", fichier[1])
          .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    }
    Note importee = ContexteEcole.executerPour(sji, () -> notesRepository.findAll().getFirst());
    String saisie = """
        {"inscriptionPedagogiqueId": %d, "evaluationId": %d, "valeur": 11.5, "statut": "PRESENT"}
        """.formatted(importee.getInscriptionPedagogique().getId(),
        importee.getEvaluation().getId());

    // Quand le gestionnaire corrige la note à la main, puis la saisit une seconde fois
    mockMvc.perform(post("/api/v1/notes").with(jeton(gestionnaire))
            .contentType(MediaType.APPLICATION_JSON).content(saisie))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.origine").value("SAISIE"))
        .andExpect(jsonPath("$.noteRemplaceeId").value(importee.getId()));
    mockMvc.perform(post("/api/v1/notes").with(jeton(gestionnaire))
            .contentType(MediaType.APPLICATION_JSON).content(saisie))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.creee").value(false));
    // Et qu'un utilisateur sans NOTE_SAISIR essaie
    SessionUtilisateur importateur = session(avecRole("import@sji.test", sji,
        "DONNEES_IMPORTER"));
    mockMvc.perform(post("/api/v1/notes").with(jeton(importateur))
            .contentType(MediaType.APPLICATION_JSON).content(saisie))
        .andExpect(status().isForbidden());
    entityManager.flush();
    entityManager.clear();

    // Alors la note importée reste en base, inactive, remplacée par la note saisie
    ContexteEcole.executerPour(sji, () -> {
      assertThat(notesRepository.findAll())
          .extracting(Note::getValeur, Note::getStatut, Note::getOrigine, Note::isActive)
          .containsExactlyInAnyOrder(
              tuple(null, StatutNote.ABSENT, OrigineNote.IMPORT, false),
              tuple(new BigDecimal("11.50"), StatutNote.PRESENT, OrigineNote.SAISIE, true));
      assertThat(journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
          "Note", importee.getId(), "NOTE_REMPLACEE")).hasSize(1);
      return null;
    });
    // Et le gestionnaire académique prédéfini a la permission NOTE_SAISIR (V19)
    assertThat(entityManager.createNativeQuery("select count(*) from role_permission rp "
            + "join role r on r.id = rp.role_id join permission p on p.id = rp.permission_id "
            + "where r.code = 'GESTIONNAIRE_ACADEMIQUE' and r.ecole_id is null "
            + "and p.code = 'NOTE_SAISIR'").getSingleResult())
        .isEqualTo(1L);
  }

  @Test
  void lesAcquisDesAnneesAnterieuresSImportentSurLAnneeOuverte() throws Exception {
    // Étant donné la maquette de l'année ouverte et les étudiants
    for (String[] fichier : new String[][] {{"MAQUETTE", MAQUETTE},
        {"ETUDIANTS_INSCRIPTIONS", ETUDIANTS}}) {
      valider(lireId(televerser(fichier[0], "fichier.csv", fichier[1])
          .andReturn().getResponse().getContentAsString())).andExpect(status().isOk());
    }

    // Quand les acquis sont importés : un de l'année clôturée 2025-2026 (sans maquette), une
    // équivalence de l'année ouverte, des crédits contraires à la maquette de l'année ouverte
    String acquis = """
        matricule;code_ec;annee;credits;origine;date_acquisition
        ETU-0002;EC-ALGO1;2025-2026;4;IMPORT_HISTORIQUE;10/07/2026
        ETU-0002;EC-PROG1;2026-2027;3;EQUIVALENCE;
        ETU-0001;EC-ALGO1;2026-2027;5;EQUIVALENCE;
        """;
    Long importId = lireId(televerser("ACQUIS", "acquis.csv", acquis)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.anomalies.length()").value(1))
        .andExpect(jsonPath("$.anomalies[0].ligne").value(4))
        .andExpect(jsonPath("$.anomalies[0].code").value("CREDITS_INCOHERENTS"))
        .andReturn().getResponse().getContentAsString());
    valider(importId).andExpect(status().isOk()).andExpect(jsonPath("$.importees").value(2));

    // Alors les acquis sont enregistrés, et un second import ne les duplique pas
    ContexteEcole.executerPour(sji, () -> {
      assertThat(acquisRepository.findAll())
          .extracting(a -> a.getEtudiant().getMatricule(), a -> a.getEc().getCodeEC(),
              a -> a.getAnneeAcademique().getCode(), AcquisEC::getCredits,
              AcquisEC::getOrigine, AcquisEC::getDateAcquisition, AcquisEC::getImportId)
          .containsExactlyInAnyOrder(
              tuple("ETU-0002", "EC-ALGO1", "2025-2026", 4, OrigineAcquis.IMPORT_HISTORIQUE,
                  LocalDate.of(2026, 7, 10), importId),
              tuple("ETU-0002", "EC-PROG1", "2026-2027", 3, OrigineAcquis.EQUIVALENCE,
                  LocalDate.of(2027, 7, 31), importId));
      return null;
    });
    televerser("ACQUIS", "acquis.csv", acquis)
        .andExpect(jsonPath("$.anomalies[0].code").value("ACQUIS_EXISTANT"))
        .andExpect(jsonPath("$.anomalies[1].code").value("ACQUIS_EXISTANT"));
  }

  /**
   * École fictive : ING1 et ING2 (tronc commun), année 2025-2026 clôturée, année 2026-2027
   * ouverte avec ses semestres et ses sessions.
   */
  private Long referentiel() {
    Cycle ing = persister(new Cycle("ING", "Cycle ingénieur"));
    Niveau ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, ing));
    Niveau ing2 = persister(new Niveau("ING2", 2, "Ingénieur 2", false, ing));
    persister(new Filiere("TC", "Tronc commun", ing, List.of(ing1, ing2)));
    AnneeAcademique anneePrecedente = new AnneeAcademique("2025-2026",
        LocalDate.of(2025, 10, 1), LocalDate.of(2026, 7, 31));
    anneePrecedente.ouvrir();
    anneePrecedente.cloturer();
    persister(anneePrecedente);
    AnneeAcademique anneeAcademique = new AnneeAcademique("2026-2027",
        LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31));
    anneeAcademique.ouvrir();
    persister(anneeAcademique);
    persister(new Semestre(anneeAcademique, "S1", 1));
    persister(new Semestre(anneeAcademique, "S2", 2));
    persister(new SessionEvaluation(anneeAcademique, TypeSession.NORMALE,
        LocalDate.of(2027, 1, 10), LocalDate.of(2027, 1, 31)));
    persister(new SessionEvaluation(anneeAcademique, TypeSession.RATTRAPAGE,
        LocalDate.of(2027, 2, 10), LocalDate.of(2027, 2, 20)));
    entityManager.flush();
    return anneeAcademique.getId();
  }

  private <T> T persister(T entite) {
    entityManager.persist(entite);
    return entite;
  }

  private ResultActions televerser(String type, String nom, String contenu) throws Exception {
    return mockMvc.perform(multipart("/api/v1/imports")
        .file(new MockMultipartFile("fichier", nom, "application/octet-stream", utf8(contenu)))
        .with(jeton(gestionnaire))
        .param("type", type)
        .param("anneeId", annee.toString()));
  }

  private ResultActions valider(Long importId) throws Exception {
    return mockMvc.perform(post("/api/v1/imports/" + importId + "/validation")
        .with(jeton(gestionnaire)).contentType(MediaType.APPLICATION_JSON).content("{}"));
  }

  private Utilisateur avecRole(String courriel, Long ecoleId, String... codes) {
    Role role = new Role("ROLE_" + courriel.hashCode(), "Rôle de test", ecoleId);
    for (String code : codes) {
      role.accorder(permissions.findByCode(code).orElseThrow());
    }
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Pré", "Nom", ecoleId);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateur;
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

  private static Long lireId(String json) {
    int debut = json.indexOf("\"id\":") + 5;
    int fin = json.indexOf(',', debut);
    return Long.parseLong(json.substring(debut, fin).trim());
  }
}
