package com.delibera.ecole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.securite.config.ContexteEcoleFilter;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.StatutRattachement;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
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
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrateurs d'une école depuis la console (décision 0045), sur PostgreSQL : correction d'une
 * mauvaise adresse, lien renvoyé, invitation d'un compte d'une autre école, administrateur de plus
 * après l'activation, et refus.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class AdministrateursEcoleIntegrationTest {

  private static final String CREATION = """
      {"code":"SJI","nom":"Institut Saint-Jean Ingénieur","sigle":"SJI",
       "doubleAuthentification":false,
       "administrateur":{"email":"%s","prenom":"Awa","nom":"Ndongo"}}
      """;
  private static final String ADMINISTRATEUR = """
      {"email":"%s","prenom":"Paul","nom":"Mbarga"}
      """;

  @Autowired
  MockMvc mockMvc;
  @Autowired
  EcoleRepository ecoles;
  @Autowired
  UtilisateurRepository utilisateurs;
  @Autowired
  SessionUtilisateurRepository sessions;
  @Autowired
  JetonUtilisateurRepository jetons;
  @Autowired
  RoleRepository roles;
  @Autowired
  EntityManager em;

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
  void uneMauvaiseAdresseSeCorrigeEtLAncienLienNeVautPlus() throws Exception {
    Long sji = creerEcole("admin@sjj.test");
    Utilisateur enAttente = utilisateurs.findByEmail("admin@sjj.test").orElseThrow();
    JetonUtilisateur ancien = lienActivation(enAttente);

    // Quand la plateforme corrige l'adresse
    remplacer(sji, enAttente.getId(), "admin@sji.test")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(enAttente.getId()))
        .andExpect(jsonPath("$.email").value("admin@sji.test"))
        .andExpect(jsonPath("$.prenom").value("Paul"))
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"))
        .andExpect(jsonPath("$.enAttente").value(true));

    // Alors le même compte porte la nouvelle adresse, avec un seul lien valable
    em.flush();
    em.clear();
    assertThat(utilisateurs.existsByEmail("admin@sjj.test")).isFalse();
    assertThat(jetons.findById(ancien.getId()).orElseThrow().estValide(maintenant())).isFalse();
    assertThat(liensValables(enAttente.getId(), TypeJeton.ACTIVATION)).hasSize(1);
    fiche(sji)
        .andExpect(jsonPath("$.administrateur.email").value("admin@sji.test"))
        .andExpect(jsonPath("$.administrateurs.length()").value(1))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_ADMINISTRATEUR_REMPLACE"));
  }

  @Test
  void unLienJamaisOuvertSeRenvoie() throws Exception {
    Long sji = creerEcole("admin@sji.test");
    Utilisateur admin = utilisateurs.findByEmail("admin@sji.test").orElseThrow();
    JetonUtilisateur ancien = lienActivation(admin);

    mockMvc.perform(post("/api/v1/ecoles/" + sji + "/administrateurs/" + admin.getId() + "/lien")
            .with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"));

    em.flush();
    em.clear();
    assertThat(jetons.findById(ancien.getId()).orElseThrow().estValide(maintenant())).isFalse();
    assertThat(liensValables(admin.getId(), TypeJeton.ACTIVATION)).hasSize(1);
    fiche(sji).andExpect(
        jsonPath("$.historique[0].action").value("ECOLE_LIEN_ADMINISTRATEUR_RENVOYE"));
  }

  @Test
  void remplacerParLeCompteDUneAutreEcoleLInviteEtSupprimeLeCompteEnAttente()
      throws Exception {
    Utilisateur enseignant = compte("enseignant@sjm.test", sjm, "GESTIONNAIRE_ACADEMIQUE");
    Long sji = creerEcole("erreur@sji.test");
    Long enAttenteId = utilisateurs.findByEmail("erreur@sji.test").orElseThrow().getId();

    remplacer(sji, enAttenteId, "enseignant@sjm.test")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(enseignant.getId()))
        .andExpect(jsonPath("$.prenom").value("Prénom")) // l'identité du compte ne change pas
        .andExpect(jsonPath("$.statut").value("INVITATION_ENVOYEE"))
        .andExpect(jsonPath("$.enAttente").value(true));

    em.flush();
    em.clear();
    assertThat(utilisateurs.findById(enAttenteId)).isEmpty();
    assertThat(utilisateurs.existsByEmail("erreur@sji.test")).isFalse();
    Utilisateur invite = utilisateurs.findById(enseignant.getId()).orElseThrow();
    assertThat(invite.rattachement(sji)).hasValueSatisfying(
        r -> assertThat(r.getStatut()).isEqualTo(StatutRattachement.INVITE));
    assertThat(invite.getAffectations()).anySatisfy(a -> {
      assertThat(a.vautDans(sji)).isTrue();
      assertThat(a.getRole().getCode()).isEqualTo("ADMIN_ECOLE");
    });
    assertThat(liensValables(invite.getId(), TypeJeton.INVITATION)).singleElement()
        .satisfies(j -> assertThat(j.getEcoleId()).isEqualTo(sji));
    fiche(sji)
        .andExpect(jsonPath("$.administrateurs.length()").value(1))
        .andExpect(jsonPath("$.administrateurs[0].statut").value("INVITATION_ENVOYEE"))
        .andExpect(jsonPath("$.administrateurs[0].derniereConnexion").doesNotExist());

    // L'invitation non acceptée se remplace à son tour, par une adresse libre
    remplacer(sji, enseignant.getId(), "admin@sji.test")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"));
    em.flush();
    em.clear();
    assertThat(utilisateurs.findById(enseignant.getId()).orElseThrow().rattachement(sji))
        .isEmpty();
    fiche(sji)
        .andExpect(jsonPath("$.administrateurs.length()").value(1))
        .andExpect(jsonPath("$.administrateurs[0].email").value("admin@sji.test"));
  }

  @Test
  void creerUneEcoleAvecLAdresseDUnCompteDUneAutreEcoleLInvite() throws Exception {
    Utilisateur enseignant = compte("enseignant@sjm.test", sjm, "GESTIONNAIRE_ACADEMIQUE");

    Long sji = creerEcole("enseignant@sjm.test");

    fiche(sji)
        .andExpect(jsonPath("$.administrateur.id").value(enseignant.getId()))
        .andExpect(jsonPath("$.administrateur.statut").value("INVITATION_ENVOYEE"));
    assertThat(utilisateurs.findById(enseignant.getId()).orElseThrow().getEcoleId())
        .isEqualTo(sjm);
  }

  @Test
  void unAdministrateurActifNeSeRemplacePasMaisOnPeutEnInviterUnAutre() throws Exception {
    Utilisateur admin = utilisateurs.findById(adminSjm.getUtilisateur().getId()).orElseThrow();
    admin.changerMotDePasse("$2a$10$empreinte", maintenant());

    remplacer(sjm, admin.getId(), "autre@sjm.test")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ADMINISTRATEUR_DEJA_ACTIF"));
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/administrateurs/" + admin.getId() + "/lien")
            .with(jeton(plateforme)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("ADMINISTRATEUR_DEJA_ACTIF"));

    inviter(sjm, "second@sjm.test")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.email").value("second@sjm.test"))
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"));
    fiche(sjm)
        .andExpect(jsonPath("$.administrateurs.length()").value(2))
        .andExpect(jsonPath("$.administrateurs[0].email").value("admin.sjm@ecole.test"))
        .andExpect(jsonPath("$.administrateurs[0].enAttente").value(false))
        .andExpect(jsonPath("$.administrateurs[1].enAttente").value(true))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_ADMINISTRATEUR_INVITE"));
  }

  @Test
  void lesAdressesImpossiblesEtLesComptesSansRoleSontRefuses() throws Exception {
    Utilisateur enseignant = compte("enseignant@sjm.test", sjm, "GESTIONNAIRE_ACADEMIQUE");

    inviter(sjm, "plateforme@delibera.test")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("EMAIL_DEJA_UTILISE"));
    inviter(sjm, "enseignant@sjm.test")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPTE_DEJA_DANS_L_ECOLE"));
    // Un enseignant n'est pas un administrateur : rien à remplacer
    remplacer(sjm, enseignant.getId(), "autre@sjm.test")
        .andExpect(status().isNotFound());
    // La création d'école refuse l'adresse de la plateforme, sans rien créer
    mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON)
            .content(CREATION.formatted("plateforme@delibera.test")))
        .andExpect(status().isConflict());
    assertThat(ecoles.existsByCode("SJI")).isFalse();
  }

  @Test
  void unAdministrateurDEcoleNeGerePasLesAdministrateursDepuisLaConsole() throws Exception {
    mockMvc.perform(post("/api/v1/ecoles/" + sjm + "/administrateurs").with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON)
            .content(ADMINISTRATEUR.formatted("x@sjm.test")))
        .andExpect(status().isForbidden());
    mockMvc.perform(put("/api/v1/ecoles/" + sjm + "/administrateurs/"
                + adminSjm.getUtilisateur().getId()).with(jeton(adminSjm))
            .contentType(MediaType.APPLICATION_JSON)
            .content(ADMINISTRATEUR.formatted("x@sjm.test")))
        .andExpect(status().isForbidden());
  }

  // --- Outils ---

  Long creerEcole(String email) throws Exception {
    String corps = mockMvc.perform(post("/api/v1/ecoles").with(jeton(plateforme))
            .contentType(MediaType.APPLICATION_JSON).content(CREATION.formatted(email)))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    return ((Number) JsonPath.read(corps, "$.id")).longValue();
  }

  ResultActions remplacer(Long ecole, Long utilisateurId, String email) throws Exception {
    return mockMvc.perform(put("/api/v1/ecoles/" + ecole + "/administrateurs/" + utilisateurId)
        .with(jeton(plateforme)).contentType(MediaType.APPLICATION_JSON)
        .content(ADMINISTRATEUR.formatted(email)));
  }

  ResultActions inviter(Long ecole, String email) throws Exception {
    return mockMvc.perform(post("/api/v1/ecoles/" + ecole + "/administrateurs")
        .with(jeton(plateforme)).contentType(MediaType.APPLICATION_JSON)
        .content(ADMINISTRATEUR.formatted(email)));
  }

  ResultActions fiche(Long ecole) throws Exception {
    return mockMvc.perform(get("/api/v1/ecoles/" + ecole + "/fiche").with(jeton(plateforme)))
        .andExpect(status().isOk());
  }

  JetonUtilisateur lienActivation(Utilisateur utilisateur) {
    List<JetonUtilisateur> liens = liensValables(utilisateur.getId(), TypeJeton.ACTIVATION);
    assertThat(liens).hasSize(1);
    return liens.getFirst();
  }

  List<JetonUtilisateur> liensValables(Long utilisateurId, TypeJeton type) {
    return jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateurId, type).stream()
        .filter(j -> j.estValide(maintenant()))
        .toList();
  }

  static LocalDateTime maintenant() {
    return LocalDateTime.now(ZoneOffset.UTC);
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
