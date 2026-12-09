package com.delibera.securite.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.domaine.EtapeConnexion;
import com.delibera.securite.service.AuthService;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.IdentiteConnexion;
import com.delibera.securite.service.JetonsSession;
import com.delibera.securite.service.ResultatConnexion;
import com.delibera.securite.service.VerificationSession;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@code /api/v1/auth/mobile} (décision 0008) : jeton de renouvellement dans le corps, aucun
 * cookie, aucune vérification de l'en-tête Origin, sessions ouvertes avec le canal MOBILE.
 */
@WebMvcTest(AuthMobileController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class AuthMobileControllerTest {

  private static final IdentiteConnexion IDENTITE =
      new IdentiteConnexion("Awa", "Ndongo", "a.ndongo@ecole.test", "École d'exemple", "EDE");
  private static final JetonsSession JETONS =
      new JetonsSession("acces", 900, "renouvellement", Duration.ofHours(12));

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private AuthService auth;

  @MockitoBean
  private VerificationSession verification;

  @Test
  void laConnexionDemandeLEtapeSuivanteAvecLeCanalMobile() throws Exception {
    // Étant donné un compte avec application d'authentification
    when(auth.connecter(eq("a.ndongo@ecole.test"), eq("secret"), any(),
        eq(CanalSession.MOBILE))).thenReturn(new ResultatConnexion(null,
            EtapeConnexion.CODE_TOTP, "etape", 300L, IDENTITE, 5));

    // Quand / Alors
    mockMvc.perform(post("/api/v1/auth/mobile/connexion")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"a.ndongo@ecole.test\",\"motDePasse\":\"secret\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("ETAPE_REQUISE"))
        .andExpect(jsonPath("$.etape").value("CODE_TOTP"))
        .andExpect(jsonPath("$.jetonEtape").value("etape"))
        .andExpect(jsonPath("$.session").doesNotExist());
  }

  @Test
  void leCodeOuvreUneSessionMobileAvecLeJetonDeRenouvellementDansLeCorps() throws Exception {
    // Étant donné un code correct
    when(auth.verifierCode("etape", "123456", CanalSession.MOBILE))
        .thenReturn(new ResultatConnexion(JETONS, null, null, null, IDENTITE, null));

    // Quand / Alors : jetons dans le corps, aucun cookie
    mockMvc.perform(post("/api/v1/auth/mobile/code")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"jetonEtape\":\"etape\",\"code\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(jsonPath("$.statut").value("SESSION_OUVERTE"))
        .andExpect(jsonPath("$.session.jetonAcces").value("acces"))
        .andExpect(jsonPath("$.session.expireDans").value(900))
        .andExpect(jsonPath("$.session.jetonRenouvellement").value("renouvellement"))
        .andExpect(jsonPath("$.session.sessionExpireDans").value(43200));
  }

  @Test
  void leRenouvellementLitLeJetonDuCorpsSansExigerDOrigine() throws Exception {
    // Étant donné un jeton de renouvellement valable
    when(auth.renouveler("renouvellement")).thenReturn(JETONS);

    // Quand / Alors : aucune en-tête Origin, aucun cookie
    mockMvc.perform(post("/api/v1/auth/mobile/renouvellement")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"jetonRenouvellement\":\"renouvellement\"}"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(jsonPath("$.jetonAcces").value("acces"))
        .andExpect(jsonPath("$.jetonRenouvellement").value("renouvellement"));
  }

  @Test
  void unRenouvellementSansJetonEstRefuseCommeUnCookieAbsent() throws Exception {
    // Étant donné un corps sans jeton : le service refuse un jeton absent
    when(auth.renouveler(null)).thenThrow(EchecAuthentificationException.sessionExpiree());

    // Quand / Alors
    mockMvc.perform(post("/api/v1/auth/mobile/renouvellement")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("SESSION_EXPIREE"));
  }

  @Test
  void deuxRenouvellementsSimultanesDonnentRenouvellementConcurrent() throws Exception {
    // Étant donné le même jeton présenté deux fois en même temps
    when(auth.renouveler("renouvellement"))
        .thenThrow(new OptimisticLockingFailureException("version"));

    // Quand / Alors
    mockMvc.perform(post("/api/v1/auth/mobile/renouvellement")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"jetonRenouvellement\":\"renouvellement\"}"))
        .andExpect(jsonPath("$.code").value("RENOUVELLEMENT_CONCURRENT"));
  }

  @Test
  void laDeconnexionFermeLaSessionDuJetonDuCorps() throws Exception {
    // Quand / Alors
    mockMvc.perform(post("/api/v1/auth/mobile/deconnexion")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"jetonRenouvellement\":\"renouvellement\"}"))
        .andExpect(status().isNoContent())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    verify(auth).deconnecterParJeton("renouvellement");
  }

  @Test
  void uneDeconnexionSansJetonNeFermeRien() throws Exception {
    // Quand / Alors
    mockMvc.perform(post("/api/v1/auth/mobile/deconnexion"))
        .andExpect(status().isNoContent());
    verify(auth, never()).deconnecterParJeton(any());
  }
}
