package com.delibera.portail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Décision 0048, lot 1 : codes d'activation émis par le gestionnaire, connexion de l'étudiant par
 * matricule, sessions étudiantes cloisonnées sur {@code /api/v1/etudiant/**}. Données fictives.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class PortailComptesIntegrationTest {

  private static final String MOT_DE_PASSE = "Soleil-Vert-2027";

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

  private final JsonMapper json = JsonMapper.builder().build();

  private Long ecole;
  private AnneeAcademique annee;
  private Niveau ing1;
  private Etudiant alice;
  private SessionUtilisateur gestionnaire;
  private SessionUtilisateur consultant;

  @BeforeEach
  void preparer() {
    ecole = ecoles.save(new Ecole("PTL", "École du portail fictive", "PTL",
        "Africa/Douala", false, LocalDate.of(2026, 9, 1))).getId();
    ContexteEcole.definir(ecole);
    Cycle cycle = persister(new Cycle("ING", "Cycle ingénieur"));
    ing1 = persister(new Niveau("ING1", 1, "Ingénieur 1", false, cycle));
    Filiere tc = persister(new Filiere("TC", "Tronc commun", cycle, List.of(ing1)));
    annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    persister(annee);
    alice = inscrire("ETU-0001", "Alice", tc);
    inscrire("ETU-0002", "Bruno", tc);
    gestionnaire = session(avecRole("acces@ptl.test", "ETUDIANT_ACCES_GERER"));
    consultant = session(avecRole("consult@ptl.test", "DOSSIER_CONSULTER"));
    em.flush();
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void leGestionnaireEmetLesCodesDUnNiveauEnPdf() throws Exception {
    mockMvc.perform(get("/api/v1/acces-etudiants").param("anneeId", annee.getId().toString())
            .param("niveauId", ing1.getId().toString()).with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].matricule").value("ETU-0001"))
        .andExpect(jsonPath("$[0].statut").value("SANS_ACCES"));

    byte[] pdf = mockMvc.perform(post("/api/v1/acces-etudiants/codes")
            .contentType(MediaType.APPLICATION_JSON)
            .content(corps("anneeId", annee.getId(), "niveauId", ing1.getId()))
            .with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(content().contentType(MediaType.APPLICATION_PDF))
        .andReturn().getResponse().getContentAsByteArray();
    assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");

    mockMvc.perform(get("/api/v1/acces-etudiants").param("anneeId", annee.getId().toString())
            .param("niveauId", ing1.getId().toString()).with(jeton(gestionnaire)))
        .andExpect(jsonPath("$[0].statut").value("CODE_EN_ATTENTE"))
        .andExpect(jsonPath("$[0].codeExpireLe").isNotEmpty());
    // Sans « tous », personne n'est plus sans code
    mockMvc.perform(post("/api/v1/acces-etudiants/codes").contentType(MediaType.APPLICATION_JSON)
            .content(corps("anneeId", annee.getId(), "niveauId", ing1.getId()))
            .with(jeton(gestionnaire)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("AUCUN_CODE_A_EMETTRE"));
    // Sans la permission
    mockMvc.perform(get("/api/v1/acces-etudiants").param("anneeId", annee.getId().toString())
            .param("niveauId", ing1.getId().toString()).with(jeton(consultant)))
        .andExpect(status().isForbidden());
  }

  @Test
  void lEtudiantActiveSonAccesPuisSeConnecte() throws Exception {
    String code = emettreCode();

    mockMvc.perform(activation("ETU-0001", "AAAA-BBBB", MOT_DE_PASSE))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("CODE_ACCES_INVALIDE"));
    mockMvc.perform(activation("ETU-0001", code, "court"))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("MOT_DE_PASSE_NON_CONFORME"));
    // Casse et tiret indifférents ; le code de l'école aussi
    JsonNode jetons = lire(mockMvc.perform(post("/api/v1/auth/etudiant/activation")
            .contentType(MediaType.APPLICATION_JSON)
            .content(corps("ecole", "ptl", "matricule", "ETU-0001",
                "code", code.replace("-", "").toLowerCase(), "motDePasse", MOT_DE_PASSE)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.jetonAcces").isNotEmpty())
        .andExpect(jsonPath("$.jetonRenouvellement").isNotEmpty())
        .andReturn().getResponse().getContentAsString());
    String acces = jetons.get("jetonAcces").asString();

    mockMvc.perform(get("/api/v1/etudiant/moi").header("Authorization", "Bearer " + acces))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.matricule").value("ETU-0001"))
        .andExpect(jsonPath("$.prenom").value("Alice"))
        .andExpect(jsonPath("$.ecole.code").value("PTL"));
    // Le code a servi
    mockMvc.perform(activation("ETU-0001", code, MOT_DE_PASSE))
        .andExpect(status().isUnauthorized());

    // Connexion par mot de passe
    mockMvc.perform(connexion("ETU-0001", "Mauvais-Mot-2027"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("IDENTIFIANTS_INVALIDES"));
    JsonNode session = lire(mockMvc.perform(connexion("ETU-0001", MOT_DE_PASSE))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString());

    // Renouvellement : l'ancien jeton ne sert plus
    String renouvellement = session.get("jetonRenouvellement").asString();
    JsonNode nouveaux = lire(mockMvc.perform(post("/api/v1/auth/etudiant/renouvellement")
            .contentType(MediaType.APPLICATION_JSON)
            .content(corps("jetonRenouvellement", renouvellement)))
        .andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString());
    mockMvc.perform(post("/api/v1/auth/etudiant/renouvellement")
            .contentType(MediaType.APPLICATION_JSON)
            .content(corps("jetonRenouvellement", renouvellement)))
        .andExpect(status().isUnauthorized());

    // Déconnexion : le jeton d'accès de la session est refusé
    String accesSession = nouveaux.get("jetonAcces").asString();
    mockMvc.perform(post("/api/v1/auth/etudiant/deconnexion")
            .contentType(MediaType.APPLICATION_JSON)
            .content(corps("jetonRenouvellement", nouveaux.get("jetonRenouvellement").asString())))
        .andExpect(status().isNoContent());
    mockMvc.perform(get("/api/v1/etudiant/moi").header("Authorization", "Bearer " + accesSession))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void lesJetonsEtudiantsEtDuPersonnelSontCloisonnes() throws Exception {
    String code = emettreCode();
    String acces = lire(mockMvc.perform(activation("ETU-0001", code, MOT_DE_PASSE))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
        .get("jetonAcces").asString();

    mockMvc.perform(get("/api/v1/acces-etudiants").param("anneeId", annee.getId().toString())
            .param("niveauId", ing1.getId().toString())
            .header("Authorization", "Bearer " + acces))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/moi").header("Authorization", "Bearer " + acces))
        .andExpect(status().isForbidden());
    mockMvc.perform(get("/api/v1/etudiant/moi").with(jeton(gestionnaire)))
        .andExpect(status().isForbidden());
  }

  @Test
  void cinqEchecsVerrouillentLeCompteEtUnNouveauCodeLeLibere() throws Exception {
    mockMvc.perform(activation("ETU-0001", emettreCode(), MOT_DE_PASSE))
        .andExpect(status().isOk());
    for (int i = 0; i < 5; i++) {
      mockMvc.perform(connexion("ETU-0001", "Mauvais-Mot-2027"))
          .andExpect(status().isUnauthorized());
    }
    mockMvc.perform(connexion("ETU-0001", MOT_DE_PASSE))
        .andExpect(status().isUnauthorized());

    // Mot de passe oublié : le nouveau code lève le verrouillage et remplace le mot de passe
    mockMvc.perform(activation("ETU-0001", emettreCode(), "Nouveau-Ciel-2028"))
        .andExpect(status().isOk());
    mockMvc.perform(connexion("ETU-0001", MOT_DE_PASSE))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(connexion("ETU-0001", "Nouveau-Ciel-2028"))
        .andExpect(status().isOk());
  }

  private String emettreCode() throws Exception {
    return lire(mockMvc.perform(post("/api/v1/etudiants/{id}/code-acces", alice.getId())
            .with(jeton(gestionnaire)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.codeEcole").value("PTL"))
        .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.matchesPattern(
            "[A-Z2-9]{4}-[A-Z2-9]{4}")))
        .andReturn().getResponse().getContentAsString()).get("code").asString();
  }

  private org.springframework.test.web.servlet.RequestBuilder activation(String matricule,
      String code, String motDePasse) {
    return post("/api/v1/auth/etudiant/activation").contentType(MediaType.APPLICATION_JSON)
        .content(corps("ecole", "PTL", "matricule", matricule, "code", code,
            "motDePasse", motDePasse));
  }

  private org.springframework.test.web.servlet.RequestBuilder connexion(String matricule,
      String motDePasse) {
    return post("/api/v1/auth/etudiant/connexion").contentType(MediaType.APPLICATION_JSON)
        .content(corps("ecole", "PTL", "matricule", matricule, "motDePasse", motDePasse));
  }

  private String corps(Object... cleValeur) {
    java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
    for (int i = 0; i < cleValeur.length; i += 2) {
      m.put((String) cleValeur[i], cleValeur[i + 1]);
    }
    return json.writeValueAsString(m);
  }

  private JsonNode lire(String texte) {
    return json.readTree(texte);
  }

  private Etudiant inscrire(String matricule, String prenom, Filiere filiere) {
    Etudiant etudiant = persister(new Etudiant(matricule, "Exemple", prenom, null));
    persister(new InscriptionAnnuelle(etudiant, annee, new Placement(ing1, filiere, null, null),
        StatutInscription.NOUVEAU, null, null));
    return etudiant;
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
