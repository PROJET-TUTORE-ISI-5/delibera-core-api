package com.delibera.securite.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.CompteVue;
import com.delibera.securite.service.StatutCompte;
import com.delibera.securite.service.UtilisateurService;
import com.delibera.securite.service.VerificationSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Routes de CU12 : 401 sans jeton, réponses et validation. Le service est simulé, sans
 * {@code @PreAuthorize} : les refus 403 sont vérifiés par {@code GestionComptesIntegrationTest}.
 */
@WebMvcTest(UtilisateurController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class UtilisateurControllerTest {

  private static final CompteVue.Affectation AFFECTATION = new CompteVue.Affectation(301L, 3L,
      "GESTIONNAIRE_ACADEMIQUE", "Gestionnaire académique", TypePerimetre.ECOLE, null,
      "École d'exemple", LocalDate.of(2026, 9, 1), null, true);
  private static final CompteVue.Fiche FICHE = new CompteVue.Fiche(12L, "Awa", "Ndongo",
      "a.ndongo@ecole.test", StatutCompte.EN_ATTENTE_ACTIVATION,
      Instant.parse("2026-12-07T08:00:00Z"), null, 0, null, 0, true, null,
      List.of(AFFECTATION), List.of(), false);
  private static final String CORPS_CREATION = """
      {"email":"a.ndongo@ecole.test","prenom":"Awa","nom":"Ndongo",
       "affectations":[{"roleId":3,"typePerimetre":"ECOLE","dateDebut":"2026-09-01"}]}
      """;

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private UtilisateurService utilisateurs;
  @MockitoBean
  private VerificationSession verification;

  @Test
  void sansJetonLesRoutesSontRefusees() throws Exception {
    for (MockHttpServletRequestBuilder requete : requetes()) {
      mockMvc.perform(requete).andExpect(status().isUnauthorized());
    }
    verify(utilisateurs, never()).creer(any(), any(), any(), any());
  }

  @Test
  void laListeEstUnePageDeComptes() throws Exception {
    avecPermission();
    when(utilisateurs.lister(eq("ndongo"), isNull(), any())).thenReturn(new PageImpl<>(List.of(
        new CompteVue.Resume(12L, "Awa", "Ndongo", "a.ndongo@ecole.test", StatutCompte.ACTIF,
            null, List.of("Gestionnaire académique"), false))));

    mockMvc.perform(get("/api/v1/utilisateurs").param("recherche", "ndongo").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].statut").value("ACTIF"))
        .andExpect(jsonPath("$.content[0].roles[0]").value("Gestionnaire académique"));
  }

  @Test
  void creerRenvoieLaFicheEtSonEmplacement() throws Exception {
    avecPermission();
    when(utilisateurs.creer(eq("a.ndongo@ecole.test"), eq("Awa"), eq("Ndongo"),
        eq(List.of(new CompteVue.NouvelleAffectation(3L, TypePerimetre.ECOLE, null,
            LocalDate.of(2026, 9, 1), null))))).thenReturn(FICHE);

    mockMvc.perform(post("/api/v1/utilisateurs").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content(CORPS_CREATION))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/utilisateurs/12"))
        .andExpect(jsonPath("$.statut").value("EN_ATTENTE_ACTIVATION"))
        .andExpect(jsonPath("$.affectations[0].perimetreLibelle").value("École d'exemple"))
        .andExpect(jsonPath("$.jurys").isEmpty());
  }

  @Test
  void uneCreationIncompleteEstRefusee() throws Exception {
    avecPermission();

    mockMvc.perform(post("/api/v1/utilisateurs").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email":"pas-une-adresse","prenom":"","nom":"N",
                 "affectations":[{"typePerimetre":"ECOLE"}]}
                """))
        .andExpect(status().isBadRequest());
    verify(utilisateurs, never()).creer(any(), any(), any(), any());
  }

  @Test
  void modifierNeTransmetQueLesChampsPresents() throws Exception {
    avecPermission();
    when(utilisateurs.modifier(12L, null, "Awa Marie", null)).thenReturn(FICHE);

    mockMvc.perform(patch("/api/v1/utilisateurs/12").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{\"prenom\":\"Awa Marie\"}"))
        .andExpect(status().isOk());
    verify(utilisateurs).modifier(eq(12L), isNull(), eq("Awa Marie"), isNull());
  }

  @Test
  void lesActionsRenvoientLaFicheOuRien() throws Exception {
    avecPermission();
    when(utilisateurs.desactiver(12L)).thenReturn(FICHE);
    when(utilisateurs.affecterRole(eq(12L), any())).thenReturn(AFFECTATION);

    mockMvc.perform(post("/api/v1/utilisateurs/12/desactivation").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(12));
    mockMvc.perform(post("/api/v1/utilisateurs/12/lien-activation").with(jeton()))
        .andExpect(status().isNoContent());
    mockMvc.perform(post("/api/v1/utilisateurs/12/affectations").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"roleId\":3,\"typePerimetre\":\"ECOLE\",\"dateDebut\":\"2026-09-01\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location",
            "http://localhost/api/v1/utilisateurs/12/affectations/301"));
    mockMvc.perform(delete("/api/v1/utilisateurs/12/affectations/301").with(jeton()))
        .andExpect(status().isNoContent());
    verify(utilisateurs).renvoyerLienActivation(12L);
    verify(utilisateurs).retirerAffectation(12L, 301L);
  }

  private void avecPermission() {
    when(verification.verifier(10L, 1L)).thenReturn(Set.of("UTILISATEUR_GERER"));
  }

  private static List<MockHttpServletRequestBuilder> requetes() {
    return List.of(
        get("/api/v1/utilisateurs"),
        post("/api/v1/utilisateurs").contentType(MediaType.APPLICATION_JSON)
            .content(CORPS_CREATION),
        get("/api/v1/utilisateurs/12"),
        patch("/api/v1/utilisateurs/12").contentType(MediaType.APPLICATION_JSON).content("{}"),
        post("/api/v1/utilisateurs/12/desactivation"),
        post("/api/v1/utilisateurs/12/reactivation"),
        post("/api/v1/utilisateurs/12/deverrouillage"),
        post("/api/v1/utilisateurs/12/reinitialisation-double-authentification"),
        post("/api/v1/utilisateurs/12/lien-activation"),
        post("/api/v1/utilisateurs/12/affectations").contentType(MediaType.APPLICATION_JSON)
            .content("{}"),
        delete("/api/v1/utilisateurs/12/affectations/301"));
  }

  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
