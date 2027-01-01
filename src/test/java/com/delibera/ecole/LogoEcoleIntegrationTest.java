package com.delibera.ecole;

import static com.delibera.ecole.EcoleIntegrationTest.jeton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logo de l'école (décision 0034) de bout en bout, sur PostgreSQL : dépôt par l'école et par la
 * console, contrôle, lecture avec son type, retrait, journal sans contenu, refus.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@Transactional
class LogoEcoleIntegrationTest {

  private static final String SVG = """
      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10" onload="alert(1)">
        <script>alert(2)</script><rect width="10" height="10" fill="#2f5ae5"/>
      </svg>
      """;

  @Autowired
  MockMvc mockMvc;
  @Autowired
  EcoleRepository ecoles;
  @Autowired
  EcoleService ecoleService;
  @Autowired
  UtilisateurRepository utilisateurs;
  @Autowired
  SessionUtilisateurRepository sessions;
  @Autowired
  RoleRepository roles;
  @Autowired
  JournalAuditRepository journal;

  Long sjm;
  SessionUtilisateur plateforme;
  SessionUtilisateur adminSjm;
  SessionUtilisateur sansRole;
  private int compteur;

  @BeforeEach
  void preparer() {
    sjm = ecoles.save(new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1))).getId();
    plateforme = session(compte("plateforme@delibera.test", null, "ADMIN_PLATEFORME"));
    adminSjm = session(compte("admin.sjm@ecole.test", sjm, "ADMIN_ECOLE"));
    Utilisateur simple = utilisateurs.save(new Utilisateur("simple@ecole.test", "Prénom", "Nom",
        sjm));
    sansRole = session(simple);
  }

  @Test
  void lEcoleDeposeLitEtRetireSonLogo() throws Exception {
    mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(status().isNotFound());

    byte[] png = png(64, 64);
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.png", png)
            .with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.logo").value(true));

    // La vitrine publique de l'école le sert aussi, sans jeton (décision 0053)
    mockMvc.perform(get("/api/v1/vitrine/ecoles/sjm/logo"))
        .andExpect(status().isOk())
        .andExpect(content().bytes(png));
    mockMvc.perform(get("/api/v1/vitrine/ecoles/sjm")).andExpect(jsonPath("$.logo").value(true));

    // Tout utilisateur de l'école lit le logo, avec son type et sans cache partagé
    mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(sansRole)))
        .andExpect(status().isOk())
        .andExpect(content().contentType("image/png"))
        .andExpect(content().bytes(png))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Cache-Control", "no-cache, private"));
    mockMvc.perform(get("/api/v1/ecoles/courante").with(jeton(sansRole)))
        .andExpect(jsonPath("$.logo").value(true));
    assertThat(ecoleService.logo(sjm)).isPresent();

    // Le journal garde le nom, le type, la taille et l'empreinte, jamais le contenu
    assertThat(changements()).anySatisfy(valeur -> assertThat(valeur).contains("logo.png")
        .contains("image/png").contains("empreinte").doesNotContain("iVBOR"));

    mockMvc.perform(delete("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.logo").value(false));
    mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(status().isNotFound());
    assertThat(ecoleService.logo(sjm)).isEmpty();
  }

  @Test
  void unSvgEstNettoyeEtServiSousUnePolitiqueStricte() throws Exception {
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.svg",
            SVG.getBytes(StandardCharsets.UTF_8)).with(jeton(adminSjm)))
        .andExpect(status().isOk());

    String servi = mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(content().contentType("image/svg+xml"))
        .andExpect(header().string("Content-Security-Policy",
            "default-src 'none'; style-src 'unsafe-inline'; sandbox"))
        .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertThat(servi).contains("<rect").doesNotContain("script").doesNotContain("onload");
    // Les e-mails reçoivent un PNG
    assertThat(ecoleService.logoPng(sjm, 216, 72)).hasValueSatisfying(octets ->
        assertThat(octets).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G'));
  }

  @Test
  void unLogoNonCarreEstAccepteEtReduitA512Px() throws Exception {
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "bandeau.png", png(2048, 512))
        .with(jeton(adminSjm))).andExpect(status().isOk());

    byte[] servi = mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Type", "image/png"))
        .andReturn().getResponse().getContentAsByteArray();
    java.awt.image.BufferedImage image =
        javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(servi));
    assertThat(image.getWidth()).isEqualTo(512);
    assertThat(image.getHeight()).isEqualTo(128);
  }

  @Test
  void unLogoRefuseLaisseLeLogoActuelEnPlace() throws Exception {
    byte[] png = png(32, 32);
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.png", png)
        .with(jeton(adminSjm))).andExpect(status().isOk());

    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.jpg",
            "pas une image".getBytes(StandardCharsets.UTF_8)).with(jeton(adminSjm)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("LOGO_FORMAT_INVALIDE"));
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "gros.png",
            new byte[1024 * 1024 + 1]).with(jeton(adminSjm)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.code").value("LOGO_TROP_VOLUMINEUX"));

    mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(adminSjm)))
        .andExpect(content().bytes(png));
  }

  @Test
  void seulsPARAMGERERetLaConsoleChangentLeLogo() throws Exception {
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.png", png(8, 8)))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(depot("/api/v1/ecoles/courante/logo", "logo.png", png(8, 8))
            .with(jeton(sansRole)))
        .andExpect(status().isForbidden());
    mockMvc.perform(delete("/api/v1/ecoles/courante/logo").with(jeton(sansRole)))
        .andExpect(status().isForbidden());
    mockMvc.perform(depot("/api/v1/ecoles/" + sjm + "/logo", "logo.png", png(8, 8))
            .with(jeton(adminSjm)))
        .andExpect(status().isForbidden());
    // La plateforme n'a pas d'école courante
    mockMvc.perform(get("/api/v1/ecoles/courante/logo").with(jeton(plateforme)))
        .andExpect(status().isForbidden());
  }

  @Test
  void laConsoleDeposeEtRetireLeLogoDUneEcole() throws Exception {
    byte[] png = png(16, 16);
    mockMvc.perform(depot("/api/v1/ecoles/" + sjm + "/logo", "logo.png", png)
            .with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("SJM"))
        .andExpect(jsonPath("$.logo").value(true));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/logo").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(content().bytes(png));
    mockMvc.perform(get("/api/v1/ecoles").with(jeton(plateforme)))
        .andExpect(jsonPath("$.content[?(@.code == 'SJM')].logo").value(true));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/fiche").with(jeton(plateforme)))
        .andExpect(jsonPath("$.ecole.logo").value(true))
        .andExpect(jsonPath("$.historique[0].action").value("ECOLE_MODIFIEE"));

    mockMvc.perform(delete("/api/v1/ecoles/" + sjm + "/logo").with(jeton(plateforme)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.logo").value(false));
    mockMvc.perform(get("/api/v1/ecoles/" + sjm + "/logo").with(jeton(plateforme)))
        .andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/ecoles/999999/logo").with(jeton(plateforme)))
        .andExpect(status().isNotFound());
  }

  // --- Outils ---

  /** Nouvelles valeurs des changements de l'école SJM au journal. */
  private List<String> changements() {
    return journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            "Ecole", sjm, "ECOLE_MODIFIEE").stream()
        .map(JournalAudit::getNouvelleValeur)
        .toList();
  }

  private static MockMultipartHttpServletRequestBuilder depot(String url, String nom,
      byte[] contenu) {
    MockMultipartHttpServletRequestBuilder requete = multipart(HttpMethod.PUT, url);
    requete.file(new MockMultipartFile("fichier", nom, "application/octet-stream", contenu));
    return requete;
  }

  private static byte[] png(int largeur, int hauteur) throws IOException {
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      ImageIO.write(new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB), "png",
          sortie);
      return sortie.toByteArray();
    }
  }

  private Utilisateur compte(String email, Long ecoleId, String codeRole) {
    Role role = roles.findByCodeAndEcoleIdIsNull(codeRole).orElseThrow();
    Utilisateur utilisateur = new Utilisateur(email, "Prénom", "Nom", ecoleId);
    utilisateur.affecter(role, TypePerimetre.ECOLE, null, LocalDate.of(2020, 1, 1), null);
    return utilisateurs.save(utilisateur);
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    compteur++;
    return sessions.save(new SessionUtilisateur(utilisateur, "%064d".formatted(compteur + 500),
        LocalDateTime.now(ZoneOffset.UTC), "192.0.2.10", "Navigateur de test"));
  }
}
