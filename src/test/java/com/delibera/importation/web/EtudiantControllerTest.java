package com.delibera.importation.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.service.EtudiantService;
import com.delibera.importation.service.VuesEtudiants.EtudiantVue;
import com.delibera.importation.service.VuesEtudiants.FicheEtudiant;
import com.delibera.importation.service.VuesEtudiants.InscriptionVue;
import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.VerificationSession;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Routes de consultation des étudiants : 401 sans jeton, réponses, paramètres obligatoires. Le
 * service est simulé ; les refus 403 sont vérifiés par {@code EtudiantsImportIntegrationTest}.
 */
@WebMvcTest(EtudiantController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class EtudiantControllerTest {

  private static final EtudiantVue ALICE =
      new EtudiantVue(301L, "ETU-0001", "Exemple", "Alice", "Alice Exemple", 1001L);

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private EtudiantService service;
  @MockitoBean
  private VerificationSession verification;

  @BeforeEach
  void preparer() {
    when(verification.verifier(10L, 1L)).thenReturn(Set.of("DOSSIER_CONSULTER"));
  }

  @Test
  void sansJetonLesRoutesSontRefusees() throws Exception {
    mockMvc.perform(get("/api/v1/etudiants")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/etudiants/301")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/v1/inscriptions-annuelles").param("anneeId", "51")
        .param("niveauId", "11")).andExpect(status().isUnauthorized());
    verifyNoInteractions(service);
  }

  @Test
  void laRechercheEtLaFicheRenvoientLesEtudiants() throws Exception {
    when(service.rechercher(eq("etu"), any())).thenReturn(new PageImpl<>(List.of(ALICE)));
    when(service.lire(301L)).thenReturn(new FicheEtudiant(ALICE, List.of(inscription())));

    mockMvc.perform(get("/api/v1/etudiants").param("q", "etu").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].matricule").value("ETU-0001"));
    mockMvc.perform(get("/api/v1/etudiants/301").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.etudiant.nomComplet").value("Alice Exemple"))
        .andExpect(jsonPath("$.inscriptions[0].niveauCode").value("ING1"));
  }

  @Test
  void laPopulationExigeLAnneeEtLeNiveau() throws Exception {
    when(service.inscriptions(eq(51L), eq(11L), any()))
        .thenReturn(new PageImpl<>(List.of(inscription())));

    mockMvc.perform(get("/api/v1/inscriptions-annuelles").param("anneeId", "51").with(jeton()))
        .andExpect(status().isBadRequest());
    mockMvc.perform(get("/api/v1/inscriptions-annuelles").param("anneeId", "51")
            .param("niveauId", "11").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].statut").value("NOUVEAU"))
        .andExpect(jsonPath("$.content[0].dateInscription").value("2026-10-01"));
  }

  private static InscriptionVue inscription() {
    return new InscriptionVue(401L, ALICE, 51L, "2026-2027", 11L, "ING1", 21L, "TC", null, null,
        31L, "ING1-A", StatutInscription.NOUVEAU, LocalDate.of(2026, 10, 1), 1001L);
  }

  /** Jeton d'accès du compte 1, session 10, école 3. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
