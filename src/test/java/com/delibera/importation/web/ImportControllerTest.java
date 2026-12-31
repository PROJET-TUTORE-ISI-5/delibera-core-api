package com.delibera.importation.web;

import static com.delibera.importation.fixtures.FichiersFictifs.ETUDIANTS_CSV;
import static com.delibera.importation.fixtures.FichiersFictifs.utf8;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.importation.domaine.StatutImport;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.ImportService;
import com.delibera.importation.service.VuesImport.ApercuImport;
import com.delibera.importation.service.VuesImport.DonneesValidation;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import com.delibera.importation.service.VuesImport.ImportVue;
import com.delibera.importation.service.VuesImport.RapportImport;
import com.delibera.securite.config.SecuriteConfig;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.VerificationSession;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Routes de M5 : 401 sans jeton, réponses, validation des paramètres. Le service est simulé,
 * sans {@code @PreAuthorize} : les refus 403 sont vérifiés par {@code ImportIntegrationTest}.
 */
@WebMvcTest(ImportController.class)
@Import(SecuriteConfig.class)
@EnableConfigurationProperties(SecuriteProprietes.class)
@ActiveProfiles("test")
class ImportControllerTest {

  private static final LocalDateTime A_10H = LocalDateTime.of(2026, 12, 18, 10, 0);
  private static final MockMultipartFile FICHIER = new MockMultipartFile("fichier",
      "etudiants.csv", "text/csv", utf8(ETUDIANTS_CSV));

  @Autowired
  private MockMvc mockMvc;
  @MockitoBean
  private ImportService imports;
  @MockitoBean
  private VerificationSession verification;

  @Test
  void sansJetonLesRoutesSontRefusees() throws Exception {
    for (RequestBuilder requete : List.<RequestBuilder>of(
        multipart("/api/v1/imports").file(FICHIER).param("type", "NOTES").param("anneeId", "51"),
        post("/api/v1/imports/1001/validation").contentType(MediaType.APPLICATION_JSON)
            .content("{}"),
        get("/api/v1/imports"),
        get("/api/v1/imports/1001"),
        get("/api/v1/imports/modeles/NOTES"))) {
      mockMvc.perform(requete).andExpect(status().isUnauthorized());
    }
    verify(imports, never()).analyser(any(), any(), any());
  }

  @Test
  void leTeleversementRenvoieLAperçuEtSonAdresse() throws Exception {
    avecPermission("DONNEES_IMPORTER");
    when(imports.analyser(any(), eq(TypeDonneesImport.ETUDIANTS_INSCRIPTIONS), eq(51L)))
        .thenReturn(new ApercuImport(1001L, TypeDonneesImport.ETUDIANTS_INSCRIPTIONS,
            "etudiants.csv", 51L, List.of("matricule"), List.of(),
            Map.of("matricule", "matricule"), List.of(), List.of(), 3, List.of(), false,
            A_10H.plusHours(24), 0));

    mockMvc.perform(multipart("/api/v1/imports").file(FICHIER).with(jeton())
            .param("type", "ETUDIANTS_INSCRIPTIONS").param("anneeId", "51"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "http://localhost/api/v1/imports/1001"))
        .andExpect(jsonPath("$.id").value(1001))
        .andExpect(jsonPath("$.correspondance.matricule").value("matricule"))
        .andExpect(jsonPath("$.dejaImporte").value(false));
  }

  @Test
  void unTeleversementSansFichierOuAvecUnTypeInconnuDonne400() throws Exception {
    avecPermission("DONNEES_IMPORTER");

    mockMvc.perform(multipart("/api/v1/imports").with(jeton())
            .param("type", "NOTES").param("anneeId", "51"))
        .andExpect(status().isBadRequest());
    mockMvc.perform(multipart("/api/v1/imports").file(FICHIER).with(jeton())
            .param("type", "INCONNU").param("anneeId", "51"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void laValidationTransmetLaCorrespondanceEtLesLignesExclues() throws Exception {
    avecPermission("DONNEES_IMPORTER");
    when(imports.importer(1001L, new DonneesValidation(Map.of("matricule", "Mat"), Set.of(7))))
        .thenReturn(new RapportImport(1001L, 3, 2, 1, 0, List.of()));

    mockMvc.perform(post("/api/v1/imports/1001/validation").with(jeton())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"correspondance\":{\"matricule\":\"Mat\"},\"lignesExclues\":[7]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.importees").value(2))
        .andExpect(jsonPath("$.exclues").value(1));
  }

  @Test
  void lHistoriqueEtLeDetailSeLisent() throws Exception {
    avecPermission("DONNEES_IMPORTER");
    ImportVue vue = new ImportVue(1001L, TypeDonneesImport.NOTES, "notes.csv", 51L,
        StatutImport.VALIDE, A_10H, A_10H.plusMinutes(5), null, 3, 2, 1, 0, 0);
    when(imports.lister(eq(TypeDonneesImport.NOTES), eq(51L), any()))
        .thenReturn(new PageImpl<>(List.of(vue)));
    when(imports.lire(1001L)).thenReturn(vue);

    mockMvc.perform(get("/api/v1/imports").with(jeton()).param("type", "NOTES")
            .param("anneeId", "51"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value(1001));
    mockMvc.perform(get("/api/v1/imports/1001").with(jeton()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statut").value("VALIDE"));
  }

  @Test
  void leModeleSeTelechargeEnPieceJointe() throws Exception {
    avecPermission("DONNEES_IMPORTER");
    when(imports.modele(TypeDonneesImport.NOTES, FormatModele.CSV))
        .thenReturn(new FichierModele("modele-notes.csv", "text/csv", utf8("matricule\n")));

    mockMvc.perform(get("/api/v1/imports/modeles/NOTES").with(jeton()).param("format", "CSV"))
        .andExpect(status().isOk())
        .andExpect(content().contentTypeCompatibleWith("text/csv"))
        .andExpect(header().string("Content-Disposition", containsString("modele-notes.csv")));
  }

  private void avecPermission(String permission) {
    when(verification.verifier(10L, 1L)).thenReturn(Set.of(permission));
  }

  /** Jeton d'accès du compte 1, session 10, école 3. */
  private static RequestPostProcessor jeton() {
    return jwt().jwt(j -> j.subject("1").claim("sid", 10L).claim("ecole", 3L));
  }
}
