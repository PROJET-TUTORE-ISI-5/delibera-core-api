package com.delibera.securite.web;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.ChangementEcoleService;
import com.delibera.securite.service.CompteCourant;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.delibera.securite.service.EnrolementTotp;
import com.delibera.securite.service.SessionOuverte;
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
import org.springframework.http.MediaType;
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
  @MockitoBean
  private ChangementEcoleService changementEcole;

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
        new CompteCourant.Ecole(3L, "École d'exemple", "EDE", "EDE",
            "https://ede.delibera.space"), false,
        List.of(new CompteCourant.Affectation("GESTIONNAIRE_ACADEMIQUE",
            "Gestionnaire académique",
            new CompteCourant.Perimetre(TypePerimetre.NIVEAU, 30L, "Niveau 3 · Cycle A"),
            LocalDate.of(2026, 9, 1), null)),
        List.of("DONNEES_IMPORTER", "STATS_CONSULTER"), List.of(), null,
        new CompteCourant.DoubleAuthentification(true, null),
        List.of(new CompteCourant.Ecole(4L, "Institut d'exemple", "IDE", "IDE_X", null))));

    // Quand / Alors
    mockMvc.perform(get("/api/v1/moi").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.email").value("a.ndongo@ecole.test"))
        .andExpect(jsonPath("$.creeLe").value("2026-09-01T08:00:00Z"))
        .andExpect(jsonPath("$.ecole.sigle").value("EDE"))
        .andExpect(jsonPath("$.ecole.code").value("EDE"))
        .andExpect(jsonPath("$.ecole.adresse").value("https://ede.delibera.space"))
        .andExpect(jsonPath("$.roles[0].perimetre.type").value("NIVEAU"))
        .andExpect(jsonPath("$.roles[0].perimetre.libelle").value("Niveau 3 · Cycle A"))
        .andExpect(jsonPath("$.roles[0].dateDebut").value("2026-09-01"))
        .andExpect(jsonPath("$.permissions[1]").value("STATS_CONSULTER"))
        .andExpect(jsonPath("$.jurys").isEmpty())
        .andExpect(jsonPath("$.doubleAuthentification.exigee").value(true))
        .andExpect(jsonPath("$.autresEcoles[0].sigle").value("IDE"))
        .andExpect(jsonPath("$.autresEcoles[0].adresse").doesNotExist());
    verify(verification).verifier(10L, 1L);
  }

  @Test
  void changerDEcoleRenvoieUnJetonPourLaSessionDuJeton() throws Exception {
    when(changementEcole.changer(1L, 10L, 4L))
        .thenReturn(new EmetteurJetonAcces.JetonAcces("jeton-ecole-4", 900));

    mockMvc.perform(post("/api/v1/moi/ecole-active").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{\"ecoleId\": 4}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.jetonAcces").value("jeton-ecole-4"))
        .andExpect(jsonPath("$.expireDans").value(900));
    mockMvc.perform(post("/api/v1/moi/ecole-active").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest());
  }

  // --- Actions de « Mon compte » ---

  @Test
  void sansJetonAucuneActionNEstPossible() throws Exception {
    mockMvc.perform(put("/api/v1/moi/mot-de-passe").contentType(MediaType.APPLICATION_JSON)
        .content("{}")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/moi/sessions")).andExpect(status().isUnauthorized());
    mockMvc.perform(delete("/api/v1/moi/sessions/12")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/v1/moi/sessions/fermeture-des-autres"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/v1/moi/application-authentification")
        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"123456\"}"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/v1/moi/application-authentification/confirmation")
        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"123456\"}"))
        .andExpect(status().isUnauthorized());
    verify(monCompte, never()).changerMotDePasse(any(), any(), any(), any());
    verify(monCompte, never()).fermerSession(any(), any());
  }

  @Test
  void leMotDePasseSeChangePourLaSessionDuJeton() throws Exception {
    // Étant donné un mot de passe actuel et un nouveau
    // Quand
    mockMvc.perform(put("/api/v1/moi/mot-de-passe").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"motDePasseActuel":"Ancien2026Mdp","nouveauMotDePasse":"Nouveau2026Mdp"}
                """))
        .andExpect(status().isNoContent());

    // Alors le compte et la session sont ceux du jeton
    verify(monCompte).changerMotDePasse(1L, 10L, "Ancien2026Mdp", "Nouveau2026Mdp");
  }

  @Test
  void unMotDePasseActuelFauxDonne422() throws Exception {
    doThrow(new com.delibera.commun.erreur.RegleMetierException("MOT_DE_PASSE_ACTUEL_INCORRECT",
        "Le mot de passe actuel est incorrect."))
        .when(monCompte).changerMotDePasse(any(), any(), any(), any());

    mockMvc.perform(put("/api/v1/moi/mot-de-passe").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"motDePasseActuel":"Faux","nouveauMotDePasse":"Nouveau2026Mdp"}
                """))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("MOT_DE_PASSE_ACTUEL_INCORRECT"));
  }

  @Test
  void lesSessionsDuCompteSontListees() throws Exception {
    when(monCompte.listerSessions(1L, 10L)).thenReturn(List.of(new SessionOuverte(10L,
        "Firefox", "192.0.2.10", Instant.parse("2026-12-07T08:00:00Z"),
        Instant.parse("2026-12-07T08:25:00Z"), CanalSession.MOBILE, true)));

    mockMvc.perform(get("/api/v1/moi/sessions").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(10))
        .andExpect(jsonPath("$[0].courante").value(true))
        .andExpect(jsonPath("$[0].canal").value("MOBILE"))
        .andExpect(jsonPath("$[0].ouverteLe").value("2026-12-07T08:00:00Z"));
  }

  @Test
  void uneSessionSeFermeEtLesAutresAussi() throws Exception {
    when(monCompte.fermerAutresSessions(1L, 10L)).thenReturn(2);

    mockMvc.perform(delete("/api/v1/moi/sessions/12").with(jeton()))
        .andExpect(status().isNoContent());
    mockMvc.perform(post("/api/v1/moi/sessions/fermeture-des-autres").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sessionsFermees").value(2));

    verify(monCompte).fermerSession(1L, 12L);
  }

  @Test
  void laSessionDUnAutreCompteDonne404() throws Exception {
    doThrow(new com.delibera.commun.erreur.RessourceIntrouvableException("Session", 20L))
        .when(monCompte).fermerSession(1L, 20L);

    mockMvc.perform(delete("/api/v1/moi/sessions/20").with(jeton()))
        .andExpect(status().isNotFound());
  }

  @Test
  void lApplicationDAuthentificationSeChangeEnDeuxEtapes() throws Exception {
    when(monCompte.demarrerChangementApplication(1L, "123456"))
        .thenReturn(new EnrolementTotp("JBSWY3DPEHPK3PXP", "otpauth://totp/x"));

    mockMvc.perform(post("/api/v1/moi/application-authentification").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"123456\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.secret").value("JBSWY3DPEHPK3PXP"))
        .andExpect(jsonPath("$.uri").value("otpauth://totp/x"));
    mockMvc.perform(post("/api/v1/moi/application-authentification/confirmation").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"654321\"}"))
        .andExpect(status().isNoContent());

    verify(monCompte).confirmerChangementApplication(1L, "654321");
  }

  @Test
  void unCodeQuiNAPasSixChiffresDonne400() throws Exception {
    mockMvc.perform(post("/api/v1/moi/application-authentification").with(jeton())
            .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"12ab\"}"))
        .andExpect(status().isBadRequest());
    verify(monCompte, never()).demarrerChangementApplication(any(), any());
  }

  /** Jeton d'accès du compte 1, session 10, école 3, sans permission particulière. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
