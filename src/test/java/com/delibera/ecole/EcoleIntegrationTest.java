package com.delibera.ecole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.service.AuditService;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Console de la plateforme (CU15) de bout en bout, sur PostgreSQL : création d'une école et de
 * son administrateur, code et e-mail uniques, suspension qui coupe les sessions, réactivation,
 * fiche et tableau de bord sans donnée académique, refus aux comptes d'école.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class EcoleIntegrationTest {

  private static final String CREATION = """
      {"code":"%s","nom":"Institut Saint-Jean Ingénieur","sigle":"SJI",%s
       "doubleAuthentification":true,
       "administrateur":{"email":"%s","prenom":"Awa","nom":"Ndongo"}}
      """;

  @Autowired
  MockMvc mockMvc;
  @Autowired
  EcoleRepository ecoles;
  @Autowired
  EcoleService ecoleService;
  @Autowired
  UtilisateurRepository utilisateurs;
  @Autowired
  SessionUtilisateurRepository sessions;
  @Autowired
  JetonUtilisateurRepository jetons;
  @Autowired
  RoleRepository roles;
  @Autowired
  AuditService audit;

  SessionUtilisateur plateforme;
  SessionUtilisateur adminSjm;
  Long sjm;
  private int compteur;

  @BeforeEach
  void preparer() {
    sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    plateforme = session(compte("plateforme@delibera.test", null, "ADMIN_PLATEFORME"));
    adminSjm = session(compte("admin.sjm@ecole.test", sjm, "ADMIN_ECOLE"));
  }

  @Test
  void unAdministrateurDEcoleNAccedePasALaConsole() throws Exception {
    mockMvc.perform(get("/api/v1/ecoles")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/ecoles").with(jeton(adminSjm)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton(adminSjm)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/plateforme/utilisation").with(jeton(adminSjm)))
        .andExpect(status().isForbidden());
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/suspension").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Essai\"}"))
        .andExpect(status().isForbidden());
    assertThat(ecoleService.estActive(sjm)).isTrue();
  }

  @Test
  void creerUneEcoleCreeSonAdministrateurEtEnvoieSonLien() throws Exception {
    // Quand
    Long id = creerEcole("sji", "admin@sji.test");

    // Alors : école active, fuseau par défaut, code en majuscules
    mockMvc.perform(get("/api/v1/ecoles/" + id).with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("SJI"))
        .andExpect(jsonPath("$.statut").value("ACTIVE"))
        .andExpect(jsonPath("$.fuseauHoraire").value("Africa/Douala"))
        .andExpect(jsonPath("$.doubleAuthentification").value(true))
        .andExpect(jsonPath("$.comptes.enAttenteActivation").value(1))
        .andExpect(jsonPath("$.comptes.total").value(1));
    // La liste donne les comptes de chaque école (colonne « Comptes » de la console)
    mockMvc.perform(get("/api/v1/ecoles").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[?(@.code == 'SJI')].comptes.total").value(1))
        .andExpect(jsonPath("$.content[?(@.code == 'SJM')].comptes.total").value(1));
    // et un administrateur d'école en attente d'activation, avec son lien
    Utilisateur admin = utilisateurs.findByEmail("admin@sji.test").orElseThrow();
    assertThat(admin.getEcoleId()).isEqualTo(id);
    assertThat(admin.getAffectations()).singleElement()
        .satisfies(a -> assertThat(a.getRole().getCode()).isEqualTo("ADMIN_ECOLE"));
    assertThat(jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(admin.getId(),
        TypeJeton.ACTIVATION)).hasSize(1);
    mockMvc.perform(get("/api/v1/ecoles/" + id + "/fiche").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.administrateur.email").value("admin@sji.test"))
        .andExpect(jsonPath("$.administrateur.statut").value("EN_ATTENTE_ACTIVATION"))
        .andExpect(jsonPath("$.utilisation.comptes.enAttenteActivation").value(1))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_CREEE"));
  }

  @Test
  void unCodeOuUneAdresseDejaPrisNeCreentRien() throws Exception {
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("sjm", "", "autre@sjm.test")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_DEJA_UTILISE"));
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("SJI", "", "PLATEFORME@delibera.test")))
        // L'adresse d'un compte d'une autre école l'invite (0045) ; celle de la plateforme non
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_DEJA_UTILISE"));
    assertThat(ecoles.existsByCode("SJI")).isFalse();
  }

  @Test
  void unCodeQuiNePeutPasServirDAdresseEstRefuseALaCreation() throws Exception {
    // « _ » et « - » au bord : format refusé (400) ; code réservé : 422 (décision 0053)
    for (String code : new String[] {"SJI_DLA", "-SJI", "SJI-", "S"}) {
      mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
              .contentType(MediaType.APPLICATION_JSON)
              .content(CREATION.formatted(code, "", "a@sji.test")))
          .andExpect(status().isBadRequest());
    }
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("api", "", "a@sji.test")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_RESERVE"));
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("sji-dla", "", "a@sji.test")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.code").value("SJI-DLA"))
        .andExpect(jsonPath("$.codeACorriger").value(false));
  }

  @Test
  void unAncienCodeAvecSouligneSeCorrigeUneSeuleFois() throws Exception {
    Long ancienne = ecoles.save(new Ecole("SJM_DLA", "Saint-Jean Douala", "SJD",
        "Africa/Douala", false, LocalDate.of(2026, 9, 1))).getId();
    mockMvc.perform(get("/api/v1/ecoles/" + ancienne).with(jeton(plateforme)))
        .andExpect(jsonPath("$.codeACorriger").value(true));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm).with(jeton(plateforme)))
        .andExpect(jsonPath("$.codeACorriger").value(false));

    // Un code qui sert déjà d'adresse ne se modifie pas ; seul la plateforme corrige
    mockMvc.perform(put("/api/v1/ecoles/" + sjm + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"SJM-2\"}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_NON_MODIFIABLE"));
    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"SJM-DLA\"}"))
        .andExpect(status().isForbidden());
    // Le nouveau code doit être libre, bien formé et non réservé
    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"sjm\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_DEJA_UTILISE"));
    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"www\"}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_RESERVE"));
    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"SJM_X\"}"))
        .andExpect(status().isBadRequest());

    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"sjm-dla\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("SJM-DLA"))
        .andExpect(jsonPath("$.codeACorriger").value(false));
    assertThat(ecoleService.idParCode("sjm-dla")).contains(ancienne);
    assertThat(ecoleService.idParCode("SJM_DLA")).isEmpty();
    mockMvc.perform(get("/api/v1/ecoles/" + ancienne + "/fiche").with(jeton(plateforme)))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_MODIFIEE"));

    // Une seule fois : le nouveau code ne se modifie plus
    mockMvc.perform(put("/api/v1/ecoles/" + ancienne + "/code").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"SJM-DLA-2\"}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("CODE_ECOLE_NON_MODIFIABLE"));
  }

  @Test
  void laVitrineDUneEcoleEstPubliqueEtDisparaitQuandElleEstSuspendue() throws Exception {
    mockMvc.perform(get("/api/v1/vitrine/ecoles/sjm"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("SJM"))
        .andExpect(jsonPath("$.nom").value("Saint-Jean Management"))
        .andExpect(jsonPath("$.sigle").value("SJM"))
        .andExpect(jsonPath("$.logo").value(false))
        .andExpect(jsonPath("$.comptes").doesNotExist());
    mockMvc.perform(get("/api/v1/vitrine/ecoles/sjm/logo")).andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/vitrine/ecoles/inconnue"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE"));

    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/suspension").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Contrat échu\"}"))
        .andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/vitrine/ecoles/SJM")).andExpect(status().isNotFound());
  }

  @Test
  void unSigleManquantOuUnFuseauInconnuSontRefuses() throws Exception {
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"code":"SJI","nom":"Institut","doubleAuthentification":false,
                 "administrateur":{"email":"a@sji.test","prenom":"A","nom":"B"}}
                """))
        .andExpect(status().isBadRequest());
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("SJI", "\"fuseauHoraire\":\"Afrique/Douala\",",
                "a@sji.test")))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FUSEAU_HORAIRE_INVALIDE"));
  }

  @Test
  void suspendreCoupeLesSessionsEtReactiverRendLAcces() throws Exception {
    // Étant donné un administrateur de SJM connecté
    mockMvc.perform(get("/api/v1/roles").with(jeton(adminSjm))).andExpect(status().isOk());

    // Quand la plateforme suspend SJM sans motif, puis avec
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/suspension").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\" \"}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("MOTIF_OBLIGATOIRE"));
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/suspension").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content("{\"motif\":\"Contrat échu\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("SUSPENDUE"));

    // Alors sa session ne vaut plus rien, mais ses données restent
    mockMvc.perform(get("/api/v1/roles").with(jeton(adminSjm)))
        .andExpect(status().isUnauthorized());
    assertThat(sessions.findById(adminSjm.getId()).orElseThrow().isRevoquee()).isTrue();
    assertThat(utilisateurs.findByEmail("admin.sjm@ecole.test")).isPresent();
    assertThat(ecoleService.estActive(sjm)).isFalse();

    // Et après réactivation, une nouvelle session de SJM est acceptée
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/reactivation").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ACTIVE"));
    SessionUtilisateur nouvelle = session(adminSjm.getUtilisateur());
    mockMvc.perform(get("/api/v1/roles").with(jeton(nouvelle))).andExpect(status().isOk());
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton(plateforme)))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_REACTIVEE"))
        .andExpect(jsonPath("$.historique[1].action").value("ECOLE_SUSPENDUE"))
        .andExpect(jsonPath("$.historique[1].motif").value("Contrat échu"));
  }

  @Test
  void modifierUneEcoleEstJournaliseAvecAvantEtApres() throws Exception {
    mockMvc.perform(patch("/api/v1/ecoles/" + sjm).with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"nom\":\"Saint-Jean Management School\",\"doubleAuthentification\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.nom").value("Saint-Jean Management School"))
        .andExpect(jsonPath("$.code").value("SJM"))
        .andExpect(jsonPath("$.doubleAuthentification").value(true));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton(plateforme)))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_MODIFIEE"));
  }

  @Test
  void leTableauDeBordNeMontreQueDesVolumes() throws Exception {
    // Étant donné une connexion réussie d'un utilisateur de SJM
    ContexteEcole.executerPour(sjm, () -> {
      audit.journaliser("CONNEXION_REUSSIE", "Utilisateur", adminSjm.getUtilisateur().getId(),
          null, null, null, null, null);
      return null;
    });

    // Quand
    String corps = mockMvc.perform(get("/api/v1/plateforme/utilisation").param("mois", "3")
            .with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mois.length()").value(3))
        .andExpect(jsonPath("$.ecolesParStatut.ACTIVE").value(1))
        .andExpect(jsonPath("$.ecoles[0].code").value("SJM"))
        .andExpect(jsonPath("$.ecoles[0].comptes.actifs").value(0))
        .andExpect(jsonPath("$.ecoles[0].comptes.enAttenteActivation").value(1))
        .andExpect(jsonPath("$.ecoles[0].connexionsParMois[2]").value(1))
        .andExpect(jsonPath("$.sourcesEnAttente.length()").value(0))
        .andExpect(jsonPath("$.ecoles[0].deliberationsEnCours").value(0))
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

    // Alors aucune identité de compte ni donnée académique
    assertThat(corps).doesNotContain("admin.sjm@ecole.test").doesNotContain("note");
    mockMvc.perform(get("/api/v1/plateforme/utilisation").param("mois", "0")
            .with(jeton(plateforme)))
        .andExpect(status().isUnprocessableContent());
  }

  // --- Paramétrer son école ---

  @Test
  void chaqueUtilisateurLitSonEcoleEtSeulLAdministrateurVoitLesComptes() throws Exception {
    SessionUtilisateur sansRole = session(utilisateurs.save(
        new Utilisateur("sans.role@sjm.test", "Prénom", "Nom", sjm)));

    mockMvc.perform(get("/api/v1/ecoles/courante").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("SJM"))
        .andExpect(jsonPath("$.logo").value(false))
        .andExpect(jsonPath("$.nombreComptesActifs").value(2));
    mockMvc.perform(get("/api/v1/ecoles/courante").with(jeton(sansRole)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sigle").value("SJM"))
        .andExpect(jsonPath("$.nombreComptesActifs").doesNotExist());
    mockMvc.perform(get("/api/v1/ecoles/courante").with(jeton(plateforme)))
        .andExpect(status().isForbidden());
    mockMvc.perform(patch("/api/v1/ecoles/courante").with(jeton(sansRole))
            .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"Pirate\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void lAdministrateurParametreSonEcoleSansFermerLesSessions() throws Exception {
    // Quand l'administrateur de SJM change le sigle et active la double authentification
    mockMvc.perform(patch("/api/v1/ecoles/courante").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"sigle\":\"SJMS\",\"doubleAuthentification\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sigle").value("SJMS"))
        .andExpect(jsonPath("$.nom").value("Saint-Jean Management"))
        .andExpect(jsonPath("$.doubleAuthentification").value(true));

    // Alors sa session reste ouverte, le code sera demandé à la connexion suivante
    mockMvc.perform(get("/api/v1/ecoles/courante").with(jeton(adminSjm)))
        .andExpect(status().isOk());
    assertThat(ecoleService.exigeDoubleAuthentification(sjm)).isTrue();
    // et le changement est au journal, visible de la plateforme
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton(plateforme)))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_MODIFIEE"));
    // mais l'école ne touche ni à son code ni à son statut
    mockMvc.perform(patch("/api/v1/ecoles/" + sjm).with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON).content("{\"nom\":\"X\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void desReglagesInvalidesSontRefuses() throws Exception {
    mockMvc.perform(patch("/api/v1/ecoles/courante").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON).content("{\"sigle\":\"S\"}"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(patch("/api/v1/ecoles/courante").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"fuseauHoraire\":\"Mars/Olympus\"}"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("FUSEAU_HORAIRE_INVALIDE"));
  }

  // --- Outils ---

  Long creerEcole(String code, String email) throws Exception {
    String corps = mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted(code, "", email)))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location"))
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    return ((Number) JsonPath.read(corps, "$.id")).longValue();
  }

  Utilisateur compte(String email, Long ecoleId, String codeRole) {
    Role role = roles.findByCodeAndEcoleIdIsNull(codeRole).orElseThrow();
    Utilisateur utilisateur = new Utilisateur(email, "Prénom", "Nom", ecoleId);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateurs.save(utilisateur);
  }

  SessionUtilisateur session(Utilisateur utilisateur) {
    compteur++;
    return sessions.save(new SessionUtilisateur(utilisateur, "%064d".formatted(compteur),
        LocalDateTime.now(ZoneOffset.UTC), "192.0.2.10", "Navigateur de test"));
  }

  static JwtRequestPostProcessor jeton(SessionUtilisateur session) {
    Utilisateur utilisateur = session.getUtilisateur();
    return jwt().jwt(j -> {
      j.subject(utilisateur.getId().toString())
          .claim(EmetteurJetonAcces.CLAIM_SESSION, session.getId());
      if (utilisateur.getEcoleId() != null) {
        j.claim(ContexteEcoleFilter.CLAIM_ECOLE, utilisateur.getEcoleId());
      }
    });
  }
}
