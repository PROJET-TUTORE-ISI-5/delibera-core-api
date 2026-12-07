package com.delibera.referentiel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.NiveauRepository;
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
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cycles et niveaux (décision 0002) : migrations, routes, permissions et isolation entre écoles.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class ReferentielCyclesNiveauxIntegrationTest {

  private static final String PERMISSION = "REFERENTIEL_GERER";

  @Autowired
  private MockMvc mockMvc;
  @Autowired
  private EcoleRepository ecoles;
  @Autowired
  private CycleRepository cycles;
  @Autowired
  private NiveauRepository niveaux;
  @Autowired
  private ReferentielService referentiel;
  @Autowired
  private UtilisateurRepository utilisateurs;
  @Autowired
  private SessionUtilisateurRepository sessions;
  @Autowired
  private RoleRepository roles;
  @Autowired
  private PermissionRepository permissions;
  @Autowired
  private EntityManager entityManager;

  private Long ecoleSji;
  private Long ecoleSjm;
  /** Compte et session ouverte par école : chaque jeton d'accès porte {@code sub} et {@code sid}. */
  private final Map<Long, SessionUtilisateur> sessionsParEcole = new HashMap<>();
  /** Même chose pour un compte qui a REFERENTIEL_GERER sur toute son école. */
  private final Map<Long, SessionUtilisateur> sessionsAvecPermission = new HashMap<>();

  @BeforeEach
  void preparerEcoles() {
    ecoleSji = ecoles.save(new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    ecoleSjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    for (Long ecoleId : new Long[] {ecoleSji, ecoleSjm}) {
      Utilisateur gestionnaire = utilisateurs.save(new Utilisateur(
          "gestionnaire" + ecoleId + "@ecole.test", "Gestion", "Naire", ecoleId));
      sessionsParEcole.put(ecoleId, sessions.save(new SessionUtilisateur(gestionnaire,
          "%064d".formatted(ecoleId), LocalDateTime.now(ZoneOffset.UTC), null, null)));
      // Les permissions sont relues en base à chaque requête (A8) : un vrai rôle est affecté.
      Role role = new Role("REFERENTIEL", "Référentiel", ecoleId);
      role.accorder(permissions.findByCode(PERMISSION).orElseThrow());
      roles.save(role);
      Utilisateur responsable = new Utilisateur(
          "responsable" + ecoleId + "@ecole.test", "Respon", "Sable", ecoleId);
      responsable.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
      utilisateurs.save(responsable);
      sessionsAvecPermission.put(ecoleId, sessions.save(new SessionUtilisateur(responsable,
          "%063dA".formatted(ecoleId), LocalDateTime.now(ZoneOffset.UTC), null, null)));
    }
  }

  @Test
  void sansJetonLaCreationDUnCycleEstRefusee() throws Exception {
    mockMvc.perform(post("/api/v1/cycles")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING","libelle":"Ingénieur"}
                """))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void sansPermissionLaCreationDUnCycleEstRefusee() throws Exception {
    mockMvc.perform(post("/api/v1/cycles")
            .with(jeton(ecoleSji))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING","libelle":"Ingénieur"}
                """))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
  }

  @Test
  void avecLaPermissionOnCreeEtOnLitUnCycle() throws Exception {
    String emplacement = mockMvc.perform(post("/api/v1/cycles")
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING","libelle":"Ingénieur"}
                """))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.code").value("ING"))
        .andReturn().getResponse().getHeader("Location");

    mockMvc.perform(get(emplacement).with(jeton(ecoleSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.libelle").value("Ingénieur"));

    mockMvc.perform(get("/api/v1/cycles").with(jeton(ecoleSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].code").value("ING"));
  }

  @Test
  void unCodeDeCycleDejaUtiliseDonne409() throws Exception {
    ContexteEcole.executerPour(ecoleSji, () -> cycles.save(new Cycle("ING", "Ingénieur")));

    mockMvc.perform(post("/api/v1/cycles")
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING","libelle":"Autre"}
                """))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CODE_CYCLE_DEJA_UTILISE"));
  }

  @Test
  void onCreeUneChaineDeNiveauxEtOnRefuseUneBoucle() throws Exception {
    Long cycleId = ContexteEcole.executerPour(ecoleSji,
        () -> cycles.save(new Cycle("ING", "Ingénieur")).getId());

    String corpsIng3 = """
        {"code":"ING3","numero":3,"libelle":"Ing 3","diplomant":false,"cycleId":%d}
        """.formatted(cycleId);
    String corpsIng4 = """
        {"code":"ING4","numero":4,"libelle":"Ing 4","diplomant":false,"cycleId":%d}
        """.formatted(cycleId);

    Long ing3Id = lireId(mockMvc.perform(post("/api/v1/niveaux")
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content(corpsIng3))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString());

    Long ing4Id = lireId(mockMvc.perform(post("/api/v1/niveaux")
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content(corpsIng4))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString());

    mockMvc.perform(put("/api/v1/niveaux/" + ing3Id)
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING3","numero":3,"libelle":"Ing 3","diplomant":false,"cycleId":%d,\
                "niveauSuivantId":%d}
                """.formatted(cycleId, ing4Id)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.niveauSuivantId").value(ing4Id))
        .andExpect(jsonPath("$.niveauSuivantCode").value("ING4"));

    mockMvc.perform(put("/api/v1/niveaux/" + ing4Id)
            .with(jeton(ecoleSji, PERMISSION))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"ING4","numero":4,"libelle":"Ing 4","diplomant":false,"cycleId":%d,\
                "niveauSuivantId":%d}
                """.formatted(cycleId, ing3Id)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("CHAINE_NIVEAUX_EN_BOUCLE"));

    mockMvc.perform(get("/api/v1/niveaux").param("cycleId", cycleId.toString())
            .with(jeton(ecoleSji)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content.length()").value(2));
  }

  @Test
  void leReferentielDUneAutreEcoleEstInvisible() {
    Long cycleSji = ContexteEcole.executerPour(ecoleSji, () -> {
      Cycle cycle = cycles.save(new Cycle("ING", "Ingénieur"));
      niveaux.save(new Niveau("ING3", 3, "Ing 3", false, cycle));
      return cycle.getId();
    });
    ContexteEcole.executerPour(ecoleSjm, () -> cycles.save(new Cycle("ING", "Ingénieur SJM")));
    // Sans cela, findById rendrait le cycle de SJI depuis le cache de la transaction du test,
    // sans passer par la base ni par le filtre d'isolation.
    entityManager.flush();
    entityManager.clear();

    ContexteEcole.executerPour(ecoleSjm, () -> {
      assertThat(referentiel.cycle(cycleSji)).isEmpty();
      assertThat(cycles.findAll()).hasSize(1);
      assertThat(cycles.findAll().getFirst().getLibelle()).isEqualTo("Ingénieur SJM");
      assertThat(niveaux.findAll()).isEmpty();
      return null;
    });
  }

  @Test
  void referentielServiceExposeLesResumesPourM1() {
    ContexteEcole.executerPour(ecoleSji, () -> {
      Cycle cycle = cycles.save(new Cycle("ING", "Ingénieur"));
      Niveau niveau = niveaux.save(new Niveau("ING3", 3, "Ing 3", false, cycle));

      assertThat(referentiel.cycle(cycle.getId())).hasValueSatisfying(resume -> {
        assertThat(resume.code()).isEqualTo("ING");
        assertThat(resume.libelle()).isEqualTo("Ingénieur");
      });
      assertThat(referentiel.niveau(niveau.getId())).hasValueSatisfying(resume -> {
        assertThat(resume.code()).isEqualTo("ING3");
        assertThat(resume.libelleCycle()).isEqualTo("Ingénieur");
      });
      return null;
    });
  }

  /**
   * Jeton d'accès d'un compte de l'école : avec une permission, celui qui a le rôle
   * {@code REFERENTIEL_GERER}. Les autorités ne viennent pas du jeton, elles sont relues en base.
   */
  private RequestPostProcessor jeton(Long ecoleId, String... permissions) {
    SessionUtilisateur session = permissions.length == 0 ? sessionsParEcole.get(ecoleId)
        : sessionsAvecPermission.get(ecoleId);
    return jwt().jwt(jeton -> jeton
        .subject(session.getUtilisateur().getId().toString())
        .claim(ContexteEcoleFilter.CLAIM_ECOLE, ecoleId)
        .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId()));
  }

  private static Long lireId(String json) {
    int debut = json.indexOf("\"id\":") + 5;
    int fin = json.indexOf(',', debut);
    if (fin < 0) {
      fin = json.indexOf('}', debut);
    }
    return Long.parseLong(json.substring(debut, fin).trim());
  }
}
