package com.delibera.ecole.web;

import static com.delibera.ecole.web.DocumentationEcole.PROBLEME;
import static com.delibera.ecole.web.DocumentationEcole.TAG;
import static com.delibera.ecole.web.DocumentationEcole.TAG_DESCRIPTION;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.VitrineEcole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vitrine publique d'une école (décision 0053) : ce que sa page de connexion, à l'adresse
 * {@code <code>.delibera.space}, affiche avant toute connexion. Sans jeton.
 */
@RestController
@RequestMapping("/api/v1/vitrine/ecoles")
@Tag(name = TAG, description = TAG_DESCRIPTION)
@SecurityRequirements
class VitrineEcoleController {

  private static final String INTROUVABLE = "RESSOURCE_INTROUVABLE : code inconnu ou école "
      + "suspendue";

  private final EcoleService ecoles;

  VitrineEcoleController(EcoleService ecoles) {
    this.ecoles = ecoles;
  }

  @Schema(description = "Vitrine publique d'une école : son identité affichée, rien d'autre")
  record VitrineReponse(
      @Schema(description = "Code de l'école, qui donne son adresse", example = "SJI")
          String code,
      @Schema(description = "Nom", example = "Institut Saint-Jean Ingénieur") String nom,
      @Schema(description = "Sigle", example = "SJI") String sigle,
      @Schema(description = "Un logo est déposé", example = "true") boolean logo) {

    static VitrineReponse de(VitrineEcole v) {
      return new VitrineReponse(v.code(), v.nom(), v.sigle(), v.logo());
    }
  }

  @Operation(summary = "Vitrine d'une école",
      description = "Publique, sans jeton. Nom, sigle et présence d'un logo d'une école active, "
          + "par son code (sans tenir compte de la casse), pour la page de connexion de son "
          + "adresse <code>.delibera.space.")
  @ApiResponse(responseCode = "200", description = "Vitrine",
      content = @Content(schema = @Schema(implementation = VitrineReponse.class)))
  @ApiResponse(responseCode = "404", description = INTROUVABLE,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{code}")
  VitrineReponse lire(
      @Parameter(description = "Code de l'école", example = "sji") @PathVariable String code) {
    return ecoles.vitrine(code).map(VitrineReponse::de)
        .orElseThrow(() -> new RessourceIntrouvableException("École", code));
  }

  @Operation(summary = "Logo de la vitrine d'une école",
      description = "Publique, sans jeton. Servi avec son type (image/png ou image/svg+xml).")
  @ApiResponse(responseCode = "200", description = "Logo",
      content = {@Content(mediaType = "image/png"), @Content(mediaType = "image/svg+xml")})
  @ApiResponse(responseCode = "404", description = INTROUVABLE + ", ou aucun logo",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{code}/logo")
  ResponseEntity<byte[]> lireLogo(
      @Parameter(description = "Code de l'école", example = "sji") @PathVariable String code) {
    return LogoEcoleController.servir(ecoles.logoVitrine(code)
        .orElseThrow(() -> new RessourceIntrouvableException("Logo de l'école", code)));
  }
}
