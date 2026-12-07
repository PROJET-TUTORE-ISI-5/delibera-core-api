package com.delibera.securite.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.PermissionVue;
import com.delibera.securite.service.RoleService;
import com.delibera.securite.service.RoleVue;
import com.delibera.securite.service.VerificationSession;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Routes de CU16 : 401 sans jeton, réponses et validation. Le service est simulé, sans
 * {@code @PreAuthorize} : les refus 403 sont vérifiés par {@code GestionComptesIntegrationTest}.
 */
@WebMvcTest(RoleController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class RoleControllerTest {

  private static final RoleVue ROLE = new RoleVue(52L, "GESTION", "Gestion", false,
      List.of("DONNEES_IMPORTER"));
  private static final String CORPS_ROLE = """
      {"code":"GESTION","libelle":"Gestion","permissions":["DONNEES_IMPORTER"]}
      """;

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private RoleService roles;
  @MockitoBean
  private VerificationSession verification;

  @Test
  void sansJetonLesRoutesSontRefusees() throws Exception {
    for (MockHttpServletRequestBuilder requete : requetes()) {
      mockMvc.perform(requete).andExpect(status().isUnauthorized());
    }
    verify(roles, never()).creer(any(), any(), any());
  }

  @Test
  void avecRoleGererOnCreeUnRole() throws Exception {
    avecPermission("ROLE_GERER");
    when(roles.creer("GESTION", "Gestion", List.of("DONNEES_IMPORTER"))).thenReturn(ROLE);

    mockMvc.perform(post("/api/v1/roles").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content(CORPS_ROLE))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/roles/52"))
        .andExpect(jsonPath("$.code").value("GESTION"))
        .andExpect(jsonPath("$.permissions[0]").value("DONNEES_IMPORTER"));
  }

  @Test
  void avecRoleGererOnListeModifieSupprimeEtDuplique() throws Exception {
    avecPermission("ROLE_GERER");
    when(roles.lister()).thenReturn(List.of(ROLE));
    when(roles.modifier(52L, "Gestion", List.of("DONNEES_IMPORTER"))).thenReturn(ROLE);
    when(roles.dupliquer(3L, "COPIE", "Copie")).thenReturn(ROLE);
    when(roles.listerPermissions())
        .thenReturn(List.of(new PermissionVue("DONNEES_IMPORTER", "Importer", "M5")));

    mockMvc.perform(get("/api/v1/roles").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(52));
    mockMvc.perform(put("/api/v1/roles/52").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Gestion\",\"permissions\":[\"DONNEES_IMPORTER\"]}"))
        .andExpect(status().isOk());
    mockMvc.perform(delete("/api/v1/roles/52").with(jeton()))
        .andExpect(status().isNoContent());
    mockMvc.perform(post("/api/v1/roles/3/duplication").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"COPIE\",\"libelle\":\"Copie\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/roles/52"));
    mockMvc.perform(get("/api/v1/permissions").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].module").value("M5"));
    verify(roles).supprimer(52L);
  }

  @Test
  void unCodeAbsentDonne400() throws Exception {
    avecPermission("ROLE_GERER");

    mockMvc.perform(post("/api/v1/roles").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Gestion\",\"permissions\":[]}"))
        .andExpect(status().isBadRequest());
  }

  private void avecPermission(String permission) {
    when(verification.verifier(10L, 1L)).thenReturn(Set.of(permission));
  }

  private static List<MockHttpServletRequestBuilder> requetes() {
    return List.of(
        get("/api/v1/roles"),
        post("/api/v1/roles").contentType(MediaType.APPLICATION_JSON).content(CORPS_ROLE),
        put("/api/v1/roles/52").contentType(MediaType.APPLICATION_JSON)
            .content("{\"libelle\":\"Gestion\",\"permissions\":[]}"),
        delete("/api/v1/roles/52"),
        post("/api/v1/roles/3/duplication").contentType(MediaType.APPLICATION_JSON)
            .content("{\"code\":\"COPIE\",\"libelle\":\"Copie\"}"),
        get("/api/v1/permissions"));
  }

  /** Jeton d'accès du compte 1, session 10, école 3. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
