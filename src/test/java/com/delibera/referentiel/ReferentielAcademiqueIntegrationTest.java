package com.delibera.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.referentiel.domaine.MaquetteUE;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reste de CU01 (SPEC de M3, section 11) sur l'exemple de SJI : années, filières, classes,
 * catalogue et maquettes, à travers l'API, sur PostgreSQL (migration V8).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class ReferentielAcademiqueIntegrationTest {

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
  private JournalAuditRepository journal;
  @Autowired
  private ReferentielService referentiel;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private SessionUtilisateur lecteurSji;
  private SessionUtilisateur gestionnaireSji;
  private SessionUtilisateur gestionnaireSjm;

  // Référentiel de SJI construit par preparerSji().
  private Long ing1;
  private Long ing3;
  private Long troncCommun;
  private Long isi;
  private Long annee;
  private Long semestre5;
  private Long ue;
  private Long algo;
  private Long bd;

  @BeforeEach
  void preparer() throws Exception {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Long sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala",
        false, LocalDate.of(2026, 9, 1))).getId();
    lecteurSji = session(new Utilisateur("lecteur@sji.test", "Lec", "Teur", sji));
    gestionnaireSji = session(gestionnaire("gestion@sji.test", sji));
    gestionnaireSjm = session(gestionnaire("gestion@sjm.test", sjm));
    preparerSji();
  }

  @Test
  void lEcritureExigeLaPermissionEtLaLectureUnJeton() throws Exception {
    mockMvc.perform(get("/api/v1/filieres")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/filieres/" + isi).with(jeton(lecteurSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.niveaux.length()").value(3));
    executer(post("/api/v1/ues"), lecteurSji, """
        {"code":"X1","libelle":"Pirate"}""")
        .andExpect(status().isForbidden());
  }

  @Test
  void uneFiliereNeCouvrePasUnNiveauDUnAutreCycle() throws Exception {
    Long licence = id(executer(post("/api/v1/cycles"), gestionnaireSji, """
        {"code":"LIC","libelle":"Licence"}"""));

    executer(post("/api/v1/filieres"), gestionnaireSji, """
        {"code":"INFO","libelle":"Informatique","cycleId":%d,"niveauIds":[%d]}"""
        .formatted(licence, ing3))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("NIVEAU_HORS_CYCLE"));
  }

  @Test
  void uneClasseOuUneMaquetteDIng1OuverteAIsiEstRefusee() throws Exception {
    executer(post("/api/v1/classes"), gestionnaireSji, """
        {"anneeId":%d,"libelle":"Ing 1 ISI","niveauId":%d,"filiereId":%d}"""
        .formatted(annee, ing1, isi))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FILIERE_NE_COUVRE_PAS_NIVEAU"));
    executer(post("/api/v1/maquettes"), gestionnaireSji, maquette(ing1, isi, 40, 60, algo))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FILIERE_NE_COUVRE_PAS_NIVEAU"));
    executer(post("/api/v1/classes"), gestionnaireSji, """
        {"anneeId":%d,"libelle":"Ing 1","niveauId":%d,"filiereId":%d}"""
        .formatted(annee, ing1, troncCommun))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.filiere.code").value("TC"));
  }

  @Test
  void laMaquetteControleSesEnseignementsEtCalculeSesCredits() throws Exception {
    executer(post("/api/v1/maquettes"), gestionnaireSji, maquette(ing3, isi, 40, 50, algo))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("POURCENTAGES_INVALIDES"));
    executer(post("/api/v1/maquettes"), gestionnaireSji, maquette(ing3, isi, 40, 60, algo, algo))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("EC_EN_DOUBLE"));

    String reponse = executer(post("/api/v1/maquettes"), gestionnaireSji,
            maquette(ing3, isi, 40, 60, algo, bd))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.credits").value(6))
        .andExpect(jsonPath("$.enseignements[0].typesEvaluation.length()").value(3))
        .andReturn().getResponse().getContentAsString();
    Long maquetteId = lireId(reponse);
    Long enseignementAlgo = lireId(reponse.substring(reponse.indexOf("\"enseignements\"")));

    // Remplacer : l'enseignement du même EC garde son identifiant, les crédits suivent.
    executer(put("/api/v1/maquettes/" + maquetteId), gestionnaireSji,
            maquette(ing3, isi, 30, 70, algo))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.credits").value(3))
        .andExpect(jsonPath("$.enseignements[0].id").value(enseignementAlgo))
        .andExpect(jsonPath("$.enseignements[0].typesEvaluation[0].pourcentage").value(30));
    executer(post("/api/v1/maquettes"), gestionnaireSji, maquette(ing3, isi, 40, 60, bd))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("MAQUETTE_DEJA_DEFINIE"));

    // ReferentielService (M5, M6) renvoie la maquette chargée.
    entityManager.flush();
    entityManager.clear();
    List<MaquetteUE> maquettes = ContexteEcole.executerPour(sji,
        () -> referentiel.maquettes(annee, ing3));
    assertThat(maquettes).singleElement()
        .satisfies(m -> assertThat(m.getCredits()).isEqualTo(3));
    assertThat(journalDe("MaquetteUE", maquetteId)).containsExactly(
        "REFERENTIEL_MAQUETTE_MODIFICATION", "REFERENTIEL_MAQUETTE_CREATION");

    mockMvc.perform(delete("/api/v1/maquettes/" + maquetteId).with(jeton(gestionnaireSji)))
        .andExpect(status().isNoContent());
    mockMvc.perform(get("/api/v1/maquettes").param("anneeId", annee.toString())
            .with(jeton(lecteurSji)))
        .andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  void lAnneeSuitSonCycleDeVieEtSeFigeALaCloture() throws Exception {
    executer(post("/api/v1/annees-academiques/" + annee + "/cloture"), gestionnaireSji, "")
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("TRANSITION_ANNEE_INVALIDE"));
    executer(post("/api/v1/annees-academiques/" + annee + "/sessions-evaluation"),
        gestionnaireSji, """
        {"type":"NORMALE","dateDebut":"2027-01-15","dateFin":"2027-01-30"}""")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SESSION_DEJA_DEFINIE"));

    executer(post("/api/v1/annees-academiques/" + annee + "/ouverture"), gestionnaireSji, "")
        .andExpect(jsonPath("$.statut").value("OUVERTE"));
    executer(post("/api/v1/annees-academiques/" + annee + "/cloture"), gestionnaireSji, "")
        .andExpect(jsonPath("$.statut").value("CLOTUREE"));

    executer(post("/api/v1/annees-academiques/" + annee + "/semestres"), gestionnaireSji, """
        {"libelle":"Semestre 6","rang":2}""")
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("ANNEE_NON_MODIFIABLE"));
    executer(post("/api/v1/maquettes"), gestionnaireSji, maquette(ing3, isi, 40, 60, algo))
        .andExpect(jsonPath("$.code").value("ANNEE_NON_MODIFIABLE"));
    assertThat(journalDe("AnneeAcademique", annee)).containsExactly(
        "REFERENTIEL_ANNEE_CLOTURE", "REFERENTIEL_ANNEE_OUVERTURE",
        "REFERENTIEL_ANNEE_CREATION");
    assertThat(ContexteEcole.executerPour(sji,
        () -> referentiel.session(annee, TypeSession.NORMALE).getType()))
        .isEqualTo(TypeSession.NORMALE);
  }

  @Test
  void unNiveauEncoreUtiliseNeQuittePasLaFiliere() throws Exception {
    executer(post("/api/v1/classes"), gestionnaireSji, """
        {"anneeId":%d,"libelle":"Ing 3 ISI","niveauId":%d,"filiereId":%d}"""
        .formatted(annee, ing3, isi))
        .andExpect(status().isCreated());
    Long ing4 = ContexteEcole.executerPour(sji,
        () -> referentiel.niveauParCode("ING4").getId());

    executer(put("/api/v1/filieres/" + isi + "/niveaux"), gestionnaireSji,
        "{\"niveauIds\":[%d]}".formatted(ing4))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("NIVEAU_UTILISE"));
    assertThat(ContexteEcole.executerPour(sji, () -> referentiel.filiereCouvre(isi, ing3)))
        .isTrue();
  }

  @Test
  void leReferentielDeSjiEstInvisibleDepuisSjm() throws Exception {
    // Le cache de premier niveau du test ignorerait le filtre : chaque requête réelle a le sien.
    entityManager.flush();
    entityManager.clear();
    mockMvc.perform(get("/api/v1/annees-academiques/" + annee).with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/filieres").with(jeton(gestionnaireSjm)))
        .andExpect(jsonPath("$.content.length()").value(0));
    // SJM ne peut pas viser une filière de SJI, même par son identifiant.
    Long anneeSjm = id(executer(post("/api/v1/annees-academiques"), gestionnaireSjm, """
        {"code":"2026-2027","dateDebut":"2026-10-01","dateFin":"2027-07-31"}"""));
    executer(post("/api/v1/classes"), gestionnaireSjm, """
        {"anneeId":%d,"libelle":"Ing 3","niveauId":%d,"filiereId":%d}"""
        .formatted(anneeSjm, ing3, isi))
        .andExpect(status().isNotFound());
  }

  // --- Préparation : le cycle Ingénieur de SJI ---

  private void preparerSji() throws Exception {
    Long cycle = id(executer(post("/api/v1/cycles"), gestionnaireSji, """
        {"code":"ING","libelle":"Cycle Ingénieur"}"""));
    Long suivant = null;
    Long[] niveaux = new Long[6];
    for (int n = 5; n >= 1; n--) {
      niveaux[n] = id(executer(post("/api/v1/niveaux"), gestionnaireSji, """
          {"code":"ING%d","numero":%d,"libelle":"Ing %d","diplomant":%b,"cycleId":%d,
           "niveauSuivantId":%s}""".formatted(n, n, n, n == 5, cycle, suivant)));
      suivant = niveaux[n];
    }
    ing1 = niveaux[1];
    ing3 = niveaux[3];
    troncCommun = id(executer(post("/api/v1/filieres"), gestionnaireSji, """
        {"code":"TC","libelle":"Tronc commun","cycleId":%d,"niveauIds":[%d,%d]}"""
        .formatted(cycle, niveaux[1], niveaux[2])));
    isi = id(executer(post("/api/v1/filieres"), gestionnaireSji, """
        {"code":"ISI","libelle":"Systèmes d'information","cycleId":%d,"niveauIds":[%d,%d,%d]}"""
        .formatted(cycle, niveaux[3], niveaux[4], niveaux[5])));
    annee = id(executer(post("/api/v1/annees-academiques"), gestionnaireSji, """
        {"code":"2026-2027","dateDebut":"2026-10-01","dateFin":"2027-07-31"}"""));
    semestre5 = id(executer(post("/api/v1/annees-academiques/" + annee + "/semestres"),
        gestionnaireSji, """
        {"libelle":"Semestre 5","rang":1}"""));
    executer(post("/api/v1/annees-academiques/" + annee + "/sessions-evaluation"),
        gestionnaireSji, """
        {"type":"NORMALE","dateDebut":"2027-01-15","dateFin":"2027-01-30"}""")
        .andExpect(status().isCreated());
    ue = id(executer(post("/api/v1/ues"), gestionnaireSji, """
        {"code":"ISI3101","libelle":"Génie logiciel"}"""));
    algo = id(executer(post("/api/v1/ecs"), gestionnaireSji, """
        {"code":"ALGO","libelle":"Algorithmique"}"""));
    bd = id(executer(post("/api/v1/ecs"), gestionnaireSji, """
        {"code":"BD","libelle":"Bases de données"}"""));
  }

  /** Maquette de l'UE au niveau et à la filière donnés : CC, SN et rattrapage par EC, 3 crédits. */
  private String maquette(Long niveauId, Long filiereId, int cc, int sn, Long... ecs) {
    StringBuilder enseignements = new StringBuilder();
    for (Long ec : ecs) {
      if (!enseignements.isEmpty()) {
        enseignements.append(',');
      }
      enseignements.append("""
          {"ecId":%d,"credits":3,"typesEvaluation":[
            {"nature":"CC","libelle":"Contrôle continu","pourcentage":%d},
            {"nature":"SN","libelle":"Examen","pourcentage":%d},
            {"nature":"RAT","libelle":"Rattrapage","pourcentage":100}]}"""
          .formatted(ec, cc, sn));
    }
    return """
        {"ueId":%d,"niveauId":%d,"semestreId":%d,"obligatoire":true,"filiereIds":[%d],
         "enseignements":[%s]}""".formatted(ue, niveauId, semestre5, filiereId, enseignements);
  }

  private List<String> journalDe(String entite, Long id) {
    return ContexteEcole.executerPour(sji, () -> journal
        .findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(entite, id,
            "REFERENTIEL_")
        .stream().map(JournalAudit::getAction).toList());
  }

  // --- Outils ---

  private Utilisateur gestionnaire(String courriel, Long ecoleId) {
    Role role = new Role("REFERENTIEL", "Référentiel", ecoleId);
    role.accorder(permissions.findByCode("REFERENTIEL_GERER").orElseThrow());
    roles.save(role);
    Utilisateur utilisateur = new Utilisateur(courriel, "Gest", "Ionnaire", ecoleId);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateur;
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    Utilisateur enregistre = utilisateurs.save(utilisateur);
    return sessions.save(new SessionUtilisateur(enregistre,
        "%064d".formatted(enregistre.getId()), LocalDateTime.now(ZoneOffset.UTC), null, null));
  }

  private ResultActions executer(MockHttpServletRequestBuilder requete,
      SessionUtilisateur session, String json) throws Exception {
    return mockMvc.perform(requete.with(jeton(session))
        .contentType(MediaType.APPLICATION_JSON).content(json));
  }

  private static RequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> j
        .subject(utilisateur.getId().toString())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, utilisateur.getEcoleId())
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }

  private static Long id(ResultActions resultat) throws Exception {
    return lireId(resultat.andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString());
  }

  private static Long lireId(String json) {
    int debut = json.indexOf("\"id\":") + 5;
    int fin = json.indexOf(',', debut);
    return Long.parseLong(json.substring(debut, fin).trim());
  }
}
