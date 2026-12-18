package com.delibera.importation.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.service.SaisieNoteService;
import com.delibera.importation.service.SaisieNoteService.NoteSaisie;
import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.VerificationSession;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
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

/**
 * Route de saisie manuelle : 401 sans jeton, corps obligatoire, 201 pour une note créée, 200 pour
 * une note inchangée. Le service est simulé ; le 403 est vérifié par
 * {@code MaquetteImportIntegrationTest}.
 */
@WebMvcTest(NoteController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class NoteControllerTest {

  private static final String SAISIE = """
      {"inscriptionPedagogiqueId": 301, "evaluationId": 41, "valeur": 14.5, "statut": "PRESENT"}
      """;

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private SaisieNoteService service;
  @MockitoBean
  private VerificationSession verification;

  @BeforeEach
  void preparer() {
    when(verification.verifier(10L, 1L)).thenReturn(Set.of("NOTE_SAISIR"));
  }

  @Test
  void sansJetonLaSaisieEstRefusee() throws Exception {
    mockMvc.perform(post("/api/v1/notes").contentType(MediaType.APPLICATION_JSON)
        .content(SAISIE)).andExpect(status().isUnauthorized());
    verifyNoInteractions(service);
  }

  @Test
  void uneNoteCreeeRepond201EtUneNoteInchangee200() throws Exception {
    when(service.saisir(eq(301L), eq(41L), any(), eq(StatutNote.PRESENT)))
        .thenReturn(note(true)).thenReturn(note(false));

    mockMvc.perform(post("/api/v1/notes").with(jeton()).contentType(MediaType.APPLICATION_JSON)
            .content(SAISIE))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.origine").value("SAISIE"))
        .andExpect(jsonPath("$.noteRemplaceeId").value(500));
    mockMvc.perform(post("/api/v1/notes").with(jeton()).contentType(MediaType.APPLICATION_JSON)
            .content(SAISIE))
        .andExpect(status().isOk());
  }

  @Test
  void lInscriptionLEvaluationEtLeStatutSontObligatoires() throws Exception {
    mockMvc.perform(post("/api/v1/notes").with(jeton()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"valeur\": 12}"))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(service);
  }

  private static NoteSaisie note(boolean creee) {
    return new NoteSaisie(501L, 301L, 41L, new BigDecimal("14.50"), StatutNote.PRESENT,
        OrigineNote.SAISIE, LocalDateTime.of(2027, 1, 25, 10, 0), 500L, creee);
  }

  /** Jeton d'accès du compte 1, session 10, école 3. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
