package com.delibera.securite.web;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.CompteCourant;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.MonCompteService;
import com.delibera.securite.service.VerificationSession;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** {@code GET /api/v1/moi} : jeton obligatoire, session vérifiée, compte lu depuis {@code sub}. */
@WebMvcTest(MonCompteController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class MonCompteControllerTest {

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private MonCompteService monCompte;
  @MockitoBean
  private VerificationSession verification;

  @Test
  void sansJetonLaRouteEstRefusee() throws Exception {
    // Étant donné aucune en-tête Authorization
    // Quand / Alors
    mockMvc.perform(get("/api/v1/moi")).andExpect(status().isUnauthorized());
    verify(monCompte, never()).lire(anyLong());
  }

  @Test
  void uneSessionFermeeEstRefuseeAvantLeService() throws Exception {
    // Étant donné un jeton dont la session a été révoquée
    doThrow(EchecAuthentificationException.sessionRevoquee())
        .when(verification).verifier(10L, 1L);

    // Quand / Alors
    mockMvc.perform(get("/api/v1/moi").with(jeton()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("SESSION_REVOQUEE"));
    verify(monCompte, never()).lire(anyLong());
  }

  @Test
  void leCompteDuJetonEstRenvoye() throws Exception {
    // Étant donné le compte 1, gestionnaire d'un niveau
    when(monCompte.lire(eq(1L))).thenReturn(new CompteCourant(1L, "Awa", "Ndongo",
        "a.ndongo@ecole.test", Instant.parse("2026-09-01T08:00:00Z"),
        new CompteCourant.Ecole(3L, "École d'exemple", "EDE"), false,
        List.of(new CompteCourant.Affectation("GESTIONNAIRE_ACADEMIQUE",
            "Gestionnaire académique",
            new CompteCourant.Perimetre(TypePerimetre.NIVEAU, 30L, "Niveau 3 · Cycle A"),
            LocalDate.of(2026, 9, 1), null)),
        List.of("DONNEES_IMPORTER", "STATS_CONSULTER"), List.of(), null,
        new CompteCourant.DoubleAuthentification(true, null)));

    // Quand / Alors
    mockMvc.perform(get("/api/v1/moi").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.email").value("a.ndongo@ecole.test"))
        .andExpect(jsonPath("$.creeLe").value("2026-09-01T08:00:00Z"))
        .andExpect(jsonPath("$.ecole.sigle").value("EDE"))
        .andExpect(jsonPath("$.roles[0].perimetre.type").value("NIVEAU"))
        .andExpect(jsonPath("$.roles[0].perimetre.libelle").value("Niveau 3 · Cycle A"))
        .andExpect(jsonPath("$.roles[0].dateDebut").value("2026-09-01"))
        .andExpect(jsonPath("$.permissions[1]").value("STATS_CONSULTER"))
        .andExpect(jsonPath("$.jurys").isEmpty())
        .andExpect(jsonPath("$.doubleAuthentification.exigee").value(true));
    verify(verification).verifier(10L, 1L);
  }

  /** Jeton d'accès du compte 1, session 10, école 3, sans permission particulière. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
