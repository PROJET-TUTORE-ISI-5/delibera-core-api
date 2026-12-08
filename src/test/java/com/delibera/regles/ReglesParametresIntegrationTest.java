package com.delibera.regles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.service.ResolutionService;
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
import java.util.Optional;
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
 * M4 de bout en bout (SPEC, section 13) : règles de passage (CU02), jeux de paramètres (CU13),
 * algorithme A2, sécurité et isolation des écoles, sur PostgreSQL (migration V9).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class ReglesParametresIntegrationTest {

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
  private ResolutionService resolution;
  @Autowired
  private EntityManager entityManager;

  private Long sji;
  private SessionUtilisateur gestionnaireSji;
  private SessionUtilisateur lecteurSji;
  private SessionUtilisateur sansDroitSji;
  private SessionUtilisateur gestionnaireSjm;

  private Long cycle;
  private Long[] niveaux;
  private Long troncCommun;
  private Long isi;
  private Long gl;
  private Long annee;

  @BeforeEach
  void preparer() {
    sji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    Long sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala",
        false, LocalDate.of(2026, 9, 1))).getId();
    gestionnaireSji = session(avecRole("gestion@sji.test", sji, "REFERENTIEL_GERER",
        "REGLE_GERER", "PARAM_GERER"));
    lecteurSji = session(avecRole("lecteur@sji.test", sji, "DOSSIER_CONSULTER"));
    sansDroitSji = session(new Utilisateur("rien@sji.test", "Sans", "Droit", sji));
    gestionnaireSjm = session(avecRole("gestion@sjm.test", sjm, "REFERENTIEL_GERER",
        "REGLE_GERER", "PARAM_GERER"));
    preparerSji();
  }

  @Test
  void lesRoutesExigentUnJetonEtLaPermission() throws Exception {
    // Sans jeton : 401
    mockMvc.perform(get("/api/v1/regles-passage")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/parametres-deliberation")).andExpect(status().isUnauthorized());
    // Sans permission : 403
    mockMvc.perform(get("/api/v1/regles-passage").with(jeton(sansDroitSji)))
        .andExpect(status().isForbidden());
    // DOSSIER_CONSULTER lit les règles, sans les écrire ni voir les paramètres
    mockMvc.perform(get("/api/v1/regles-passage").with(jeton(lecteurSji)))
        .andExpect(status().isOk());
    executer(post("/api/v1/regles-passage"), lecteurSji, regleIng1("ING-N1-N2", "45", "42"))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/parametres-deliberation").with(jeton(lecteurSji)))
        .andExpect(status().isForbidden());
    // Avec la permission : 200
    mockMvc.perform(get("/api/v1/parametres-deliberation").with(jeton(gestionnaireSji)))
        .andExpect(status().isOk());
  }

  @Test
  void uneRegleSeCreeSActiveEtSeVersionne() throws Exception {
    // Étant donné une règle d'Ing 1 créée en brouillon
    String reponse = executer(post("/api/v1/regles-passage"), gestionnaireSji,
            regleIng1("ing-n1-n2", "45", "42"))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.code").value("ING-N1-N2"))
        .andExpect(jsonPath("$.statut").value("BROUILLON"))
        .andExpect(jsonPath("$.modifiable").value(true))
        .andExpect(jsonPath("$.niveauArrivee.code").value("ING2"))
        .andExpect(jsonPath("$.conditions[1].niveau.code").value("ING1"))
        .andReturn().getResponse().getContentAsString();
    Long v1 = lireId(reponse);

    // Quand on l'active
    executer(post("/api/v1/regles-passage/" + v1 + "/activation"), gestionnaireSji, "")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ACTIVE"))
        .andExpect(jsonPath("$.modifiable").value(false));

    // Alors elle ne se modifie plus : il faut une nouvelle version
    executer(put("/api/v1/regles-passage/" + v1), gestionnaireSji,
            regleIng1("ING-N1-N2", "48", "44"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("REGLE_NON_MODIFIABLE"));
    Long v2 = id(executer(post("/api/v1/regles-passage/" + v1 + "/nouvelle-version"),
        gestionnaireSji, versionIng1("48", "44")));
    executer(post("/api/v1/regles-passage/" + v1 + "/nouvelle-version"), gestionnaireSji,
            versionIng1("48", "44"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BROUILLON_EXISTANT"));

    // Et activer la version 2 archive la version 1, qui reste consultable (T09)
    executer(post("/api/v1/regles-passage/" + v2 + "/activation"), gestionnaireSji, "")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(2));
    mockMvc.perform(get("/api/v1/regles-passage/ING-N1-N2/versions").with(jeton(lecteurSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].statut").value("ACTIVE"))
        .andExpect(jsonPath("$[1].statut").value("ARCHIVEE"))
        .andExpect(jsonPath("$[1].conditions[0].valeur").value(45));
    executer(post("/api/v1/regles-passage/" + v2 + "/activation"), gestionnaireSji, "")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("REGLE_NON_ACTIVABLE"));

    assertThat(journalDe("ReglePassage", v1)).containsExactly(
        "REGLE_ARCHIVEE", "REGLE_ACTIVEE", "REGLE_CREEE");
    assertThat(journalDe("ReglePassage", v2)).containsExactly(
        "REGLE_ACTIVEE", "REGLE_NOUVELLE_VERSION");
  }

  @Test
  void lesConditionsIncoherentesSontRefusees() throws Exception {
    // Seuil limite égal à la valeur
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regleIng1("R1", "45", "45"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("SEUIL_LIMITE_INVALIDE"));
    // Seuil limite sur une condition non dérogeable
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regle("R2", niveaux[1], null,
        """
        {"ordre":1,"variable":"CREDITS_ANNUELS","operateur":"SUP_EGAL","valeur":45,
         "derogeable":false,"seuilLimite":42}"""))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("SEUIL_LIMITE_SANS_DEROGATION"));
    // Dette sans niveau visé
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regle("R3", niveaux[1], null,
        """
        {"ordre":1,"variable":"DETTE_NIVEAU","operateur":"EGAL","valeur":0,"derogeable":false}"""))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CONDITION_INCOMPLETE"));
    // Aucune condition
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regle("R4", niveaux[1], null, ""))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CONDITIONS_OBLIGATOIRES"));
    // ISI ne couvre pas Ing 1
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regle("R5", niveaux[1], isi,
        credits("45", "42")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FILIERE_NE_COUVRE_PAS_NIVEAU"));
    // Données invalides : date d'effet absente
    executer(post("/api/v1/regles-passage"), gestionnaireSji, """
        {"code":"R6","libelle":"X","niveauId":%d,"combinaison":"ET","conditions":[]}"""
        .formatted(niveaux[1]))
        .andExpect(status().isBadRequest());
    // Code déjà utilisé
    id(executer(post("/api/v1/regles-passage"), gestionnaireSji, regleIng1("R7", "45", "42")));
    executer(post("/api/v1/regles-passage"), gestionnaireSji, regleIng1("r7", "45", "42"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CODE_REGLE_DEJA_UTILISE"));
  }

  @Test
  void laRegleLaPlusPreciseSApplique() throws Exception {
    // Étant donné, en Ing 3, une règle générale, une règle d'ISI et une règle de GL actives
    Long generale = activer(id(executer(post("/api/v1/regles-passage"), gestionnaireSji,
        regle("ING-N3", niveaux[3], null, credits("45", "42")))));
    Long regleIsi = activer(id(executer(post("/api/v1/regles-passage"), gestionnaireSji,
        regle("ING-N3-ISI", niveaux[3], isi, credits("48", "44")))));
    Long regleGl = activer(id(executer(post("/api/v1/regles-passage"), gestionnaireSji, """
        {"code":"ING-N3-GL","libelle":"GL","niveauId":%d,"filiereId":%d,"specialiteId":%d,
         "dateEffet":"2026-10-01","combinaison":"ET","conditions":[%s]}"""
        .formatted(niveaux[3], isi, gl, credits("50", "47")))));
    entityManager.flush();
    entityManager.clear();

    // Alors A2 choisit la spécialité, puis la filière, puis la règle générale
    assertThat(appliquee(isi, gl)).contains(regleGl);
    assertThat(appliquee(isi, null)).contains(regleIsi);
    assertThat(appliquee(troncCommun, null)).contains(generale);
  }

  @Test
  void lesParametresSeVersionnentEtLeJeuLePlusPrecisSApplique() throws Exception {
    // Étant donné un jeu actif pour l'école et un pour le cycle Ingénieur
    Long ecole = activerJeu(id(executer(post("/api/v1/parametres-deliberation"),
        gestionnaireSji, jeu("ECOLE", null, "10", "7"))));
    Long jeuCycle = activerJeu(id(executer(post("/api/v1/parametres-deliberation"),
        gestionnaireSji, jeu("CYCLE", cycle, "10", "6"))));

    // Alors le cycle couvre Ing 1 à Ing 5, l'école plus aucun niveau
    mockMvc.perform(get("/api/v1/parametres-deliberation/" + jeuCycle)
            .with(jeton(gestionnaireSji)))
        .andExpect(jsonPath("$.portee").value("CYCLE"))
        .andExpect(jsonPath("$.niveauxAppliques.length()").value(5));
    mockMvc.perform(get("/api/v1/parametres-deliberation/" + ecole).with(jeton(gestionnaireSji)))
        .andExpect(jsonPath("$.niveauxAppliques.length()").value(0));
    mockMvc.perform(get("/api/v1/parametres-deliberation/applicable")
            .param("anneeId", annee.toString()).param("niveauId", niveaux[3].toString())
            .with(jeton(gestionnaireSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(jeuCycle));

    // Un second jeu de même portée, une note éliminatoire trop haute : refusés
    executer(post("/api/v1/parametres-deliberation"), gestionnaireSji,
            jeu("CYCLE", cycle, "10", "7"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PORTEE_DEJA_COUVERTE"));
    executer(post("/api/v1/parametres-deliberation"), gestionnaireSji, """
        {"anneeId":%d,"portee":"NIVEAU","niveauId":%d,%s}"""
        .formatted(annee, niveaux[5], reglages("10", "10")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("NOTE_ELIMINATOIRE_INVALIDE"));

    // Un jeu actif non figé se modifie sur place
    executer(put("/api/v1/parametres-deliberation/" + jeuCycle), gestionnaireSji,
            jeu("CYCLE", cycle, "12", "6"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ACTIVE"))
        .andExpect(jsonPath("$.noteValidation").value(12));

    // La version 2, activée, remplace la version 1
    Long v2 = id(executer(post("/api/v1/parametres-deliberation/" + jeuCycle
        + "/nouvelle-version"), gestionnaireSji, "{" + reglages("10", "5") + "}"));
    activerJeu(v2);
    mockMvc.perform(get("/api/v1/parametres-deliberation/" + jeuCycle)
            .with(jeton(gestionnaireSji)))
        .andExpect(jsonPath("$.statut").value("ARCHIVEE"))
        .andExpect(jsonPath("$.modifiable").value(false));
    assertThat(journalDe("ParametreDeliberation", jeuCycle)).containsExactly(
        "PARAMETRES_ARCHIVES", "PARAMETRES_MODIFIES", "PARAMETRES_ACTIVES", "PARAMETRES_CREES");
  }

  @Test
  void sansJeuActifAucunParametreNeSApplique() throws Exception {
    mockMvc.perform(get("/api/v1/parametres-deliberation/applicable")
            .param("anneeId", annee.toString()).param("niveauId", niveaux[1].toString())
            .with(jeton(gestionnaireSji)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("AUCUN_PARAMETRE_ACTIF"));
  }

  @Test
  void lesReglesEtParametresDeSjiSontInvisiblesDepuisSjm() throws Exception {
    Long regle = id(executer(post("/api/v1/regles-passage"), gestionnaireSji,
        regleIng1("ING-N1-N2", "45", "42")));
    Long jeu = id(executer(post("/api/v1/parametres-deliberation"), gestionnaireSji,
        jeu("ECOLE", null, "10", "7")));
    // Le cache de premier niveau du test ignorerait le filtre : chaque requête réelle a le sien.
    entityManager.flush();
    entityManager.clear();

    mockMvc.perform(get("/api/v1/regles-passage").with(jeton(gestionnaireSjm)))
        .andExpect(jsonPath("$.content.length()").value(0));
    mockMvc.perform(get("/api/v1/regles-passage/" + regle).with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/parametres-deliberation/" + jeu).with(jeton(gestionnaireSjm)))
        .andExpect(status().isNotFound());
    // SJM ne peut pas viser un niveau de SJI, même par son identifiant
    executer(post("/api/v1/regles-passage"), gestionnaireSjm, regleIng1("SJM-1", "45", "42"))
        .andExpect(status().isNotFound());
  }

  // --- Préparation : le cycle Ingénieur de SJI ---

  private void preparerSji() {
    ContexteEcole.executerPour(sji, () -> {
      Cycle ing = persister(new Cycle("ING", "Cycle Ingénieur"));
      Niveau[] n = new Niveau[6];
      for (int i = 1; i <= 5; i++) {
        n[i] = persister(new Niveau("ING" + i, i, "Ing " + i, i == 5, ing));
      }
      for (int i = 1; i < 5; i++) {
        n[i].definirNiveauSuivant(n[i + 1]);
      }
      Filiere tc = persister(new Filiere("TC", "Tronc commun", ing, List.of(n[1], n[2])));
      Filiere fIsi = persister(new Filiere("ISI", "Systèmes d'information", ing,
          List.of(n[3], n[4], n[5])));
      Specialite spGl = persister(new Specialite("GL", "Génie logiciel", fIsi));
      AnneeAcademique a = persister(new AnneeAcademique("2026-2027",
          LocalDate.of(2026, 10, 1), LocalDate.of(2027, 7, 31)));
      entityManager.flush();
      cycle = ing.getId();
      niveaux = new Long[6];
      for (int i = 1; i <= 5; i++) {
        niveaux[i] = n[i].getId();
      }
      troncCommun = tc.getId();
      isi = fIsi.getId();
      gl = spGl.getId();
      annee = a.getId();
      return null;
    });
  }

  private <T> T persister(T entite) {
    entityManager.persist(entite);
    return entite;
  }

  private String regleIng1(String code, String valeur, String seuil) {
    return regle(code, niveaux[1], null, credits(valeur, seuil) + """
        ,{"ordre":2,"variable":"DETTE_NIVEAU","operateur":"EGAL","valeur":0,
          "derogeable":false,"niveauId":%d}""".formatted(niveaux[1]));
  }

  private String versionIng1(String valeur, String seuil) {
    return """
        {"libelle":"Passage révisé","dateEffet":"2027-10-01","combinaison":"ET",
         "conditions":[%s]}""".formatted(credits(valeur, seuil));
  }

  private static String regle(String code, Long niveauId, Long filiereId, String conditions) {
    return """
        {"code":"%s","libelle":"Passage","niveauId":%d,"filiereId":%s,"specialiteId":null,
         "dateEffet":"2026-10-01","combinaison":"ET","conditions":[%s]}"""
        .formatted(code, niveauId, filiereId, conditions);
  }

  private static String credits(String valeur, String seuil) {
    return """
        {"ordre":1,"variable":"CREDITS_ANNUELS","operateur":"SUP_EGAL","valeur":%s,
         "derogeable":true,"seuilLimite":%s}""".formatted(valeur, seuil);
  }

  private String jeu(String portee, Long cycleId, String validation, String eliminatoire) {
    return """
        {"anneeId":%d,"portee":"%s","cycleId":%s,"niveauId":null,%s}"""
        .formatted(annee, portee, cycleId, reglages(validation, eliminatoire));
  }

  private static String reglages(String validation, String eliminatoire) {
    return """
        "creditsAnnee":60,"noteValidation":%s,"noteEliminatoire":%s,"capitalisationEC":true,
        "modeRattrapage":"REMPLACE_SN","modeMoyenne":"PONDEREE_PAR_CREDITS",
        "combinaisonCC":"MOYENNE","traitementAbsence":"ZERO","delaiReclamationJours":7,
        "historiqueAnnees":3""".formatted(validation, eliminatoire);
  }

  private Long activer(Long regleId) throws Exception {
    executer(post("/api/v1/regles-passage/" + regleId + "/activation"), gestionnaireSji, "")
        .andExpect(status().isOk());
    return regleId;
  }

  private Long activerJeu(Long jeuId) throws Exception {
    executer(post("/api/v1/parametres-deliberation/" + jeuId + "/activation"), gestionnaireSji,
        "").andExpect(status().isOk());
    return jeuId;
  }

  private Optional<Long> appliquee(Long filiereId, Long specialiteId) {
    return ContexteEcole.executerPour(sji,
        () -> resolution.regleApplicable(niveaux[3], filiereId, specialiteId)
            .map(ReglePassage::getId));
  }

  private List<String> journalDe(String entite, Long id) {
    return ContexteEcole.executerPour(sji, () -> journal
        .findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(entite, id, "")
        .stream().map(JournalAudit::getAction).toList());
  }

  // --- Outils ---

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
