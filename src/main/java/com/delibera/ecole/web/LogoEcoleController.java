package com.delibera.ecole.web;

import static com.delibera.ecole.web.DocumentationEcole.PROBLEME;
import static com.delibera.ecole.web.DocumentationEcole.TAG;
import static com.delibera.ecole.web.DocumentationEcole.TAG_DESCRIPTION;

import com.delibera.ecole.service.EcoleCouranteService;
import com.delibera.ecole.service.GestionEcolesService;
import com.delibera.ecole.service.Logo;
import com.delibera.ecole.web.EcoleCouranteController.EcoleCouranteReponse;
import com.delibera.ecole.web.EcoleDto.EcoleReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Logo de l'école (décision 0034) : celui de l'école du jeton ({@code PARAM_GERER} pour le
 * changer) et, depuis la console, celui de n'importe quelle école ({@code ECOLE_GERER}).
 */
@RestController
@RequestMapping("/api/v1/ecoles")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class LogoEcoleController {

  private static final String REGLES = " PNG, JPEG ou SVG reconnu à son contenu, 1 Mo au plus, "
      + "de toutes proportions. Une image PNG ou JPEG est réduite à 512 px au plus grand côté, "
      + "proportions gardées, et enregistrée en PNG ; elle fait 8 192 px de côté au plus au "
      + "dépôt. Un SVG reste vectoriel ; il doit avoir une viewBox, ou une largeur et une "
      + "hauteur. Un SVG "
      + "est nettoyé avant d'être stocké : scripts, attributs on*, liens, images, styles et "
      + "ressources externes sont retirés. Journalisé (ECOLE_MODIFIEE : nom, type, taille et "
      + "empreinte du fichier).";
  private static final String REFUS_422 = "LOGO_FORMAT_INVALIDE, LOGO_TROP_VOLUMINEUX : le "
      + "logo actuel reste en place";

  private final EcoleCouranteService courante;
  private final GestionEcolesService gestion;

  LogoEcoleController(EcoleCouranteService courante, GestionEcolesService gestion) {
    this.courante = courante;
    this.gestion = gestion;
  }

  @Operation(summary = "Lire le logo de son école",
      description = "Tout utilisateur d'une école. Contenu servi avec son type (image/png ou "
          + "image/svg+xml), sans mise en cache partagée.")
  @ApiResponse(responseCode = "200", description = "Logo",
      content = {@Content(mediaType = "image/png"), @Content(mediaType = "image/svg+xml")})
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : aucun logo déposé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/courante/logo")
  ResponseEntity<byte[]> lireLogoCourant() {
    return servir(courante.logo());
  }

  @Operation(summary = "Déposer le logo de son école",
      description = "Permission : PARAM_GERER. Remplace le logo actuel." + REGLES)
  @ApiResponse(responseCode = "200", description = "École, avec logo",
      content = @Content(schema = @Schema(implementation = EcoleCouranteReponse.class)))
  @ApiResponse(responseCode = "400", description = "Fichier absent",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission PARAM_GERER "
      + "absente", content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = REFUS_422,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping(path = "/courante/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  EcoleCouranteReponse deposerLogoCourant(
      @Parameter(description = "Fichier PNG ou SVG") @RequestPart("fichier")
          MultipartFile fichier) {
    return EcoleCouranteReponse.de(
        courante.changerLogo(octets(fichier), fichier.getOriginalFilename()));
  }

  @Operation(summary = "Retirer le logo de son école",
      description = "Permission : PARAM_GERER. L'en-tête revient au sigle ; les documents déjà "
          + "générés gardent leur logo. Sans effet sans logo. Journalisé (ECOLE_MODIFIEE).")
  @ApiResponse(responseCode = "200", description = "École, sans logo",
      content = @Content(schema = @Schema(implementation = EcoleCouranteReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission PARAM_GERER "
      + "absente", content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/courante/logo")
  EcoleCouranteReponse retirerLogoCourant() {
    return EcoleCouranteReponse.de(courante.retirerLogo());
  }

  @Operation(summary = "Lire le logo d'une école", description = "CU15. Permission : ECOLE_GERER.")
  @ApiResponse(responseCode = "200", description = "Logo",
      content = {@Content(mediaType = "image/png"), @Content(mediaType = "image/svg+xml")})
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : ECOLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : école ou logo",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{ecoleId}/logo")
  ResponseEntity<byte[]> lireLogo(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId) {
    return servir(gestion.logo(ecoleId));
  }

  @Operation(summary = "Déposer le logo d'une école",
      description = "CU15. Permission : ECOLE_GERER. À la création ou plus tard ; remplace le "
          + "logo actuel." + REGLES)
  @ApiResponse(responseCode = "200", description = "École, avec logo",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Fichier absent",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : ECOLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = REFUS_422,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping(path = "/{ecoleId}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  EcoleReponse deposerLogo(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Parameter(description = "Fichier PNG ou SVG") @RequestPart("fichier")
          MultipartFile fichier) {
    return EcoleReponse.de(
        gestion.changerLogo(ecoleId, octets(fichier), fichier.getOriginalFilename()));
  }

  @Operation(summary = "Retirer le logo d'une école",
      description = "CU15. Permission : ECOLE_GERER. Sans effet sans logo. Journalisé "
          + "(ECOLE_MODIFIEE).")
  @ApiResponse(responseCode = "200", description = "École, sans logo",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : ECOLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/{ecoleId}/logo")
  EcoleReponse retirerLogo(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId) {
    return EcoleReponse.de(gestion.retirerLogo(ecoleId));
  }

  /**
   * Logo avec son type. Un SVG est servi avec une politique de sécurité qui interdit tout script
   * et toute ressource externe, même s'il était ouvert seul dans le navigateur.
   */
  /** Logo servi avec son type, sans cache partagé ni exécution possible (SVG). */
  static ResponseEntity<byte[]> servir(Logo logo) {
    boolean svg = Logo.SVG.equals(logo.type());
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(logo.type()))
        .cacheControl(CacheControl.noCache().cachePrivate())
        .header("X-Content-Type-Options", "nosniff")
        .header("Content-Security-Policy",
            "default-src 'none'; style-src 'unsafe-inline'; sandbox")
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
            .filename(svg ? "logo.svg" : "logo.png").build().toString())
        .body(logo.contenu());
  }

  private static byte[] octets(MultipartFile fichier) {
    try {
      return fichier.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException("Lecture du fichier déposé impossible.", e);
    }
  }
}
