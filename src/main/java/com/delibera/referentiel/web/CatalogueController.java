package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.CatalogueService;
import com.delibera.referentiel.service.VuesReferentiel.ElementCatalogueVue;
import com.delibera.referentiel.web.RequetesReferentiel.CodeLibelleRequete;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Catalogue des UE et des EC de l'école (CU01, BF03).
 *
 * <p>Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class CatalogueController {

  private final CatalogueService service;

  CatalogueController(CatalogueService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les UE du catalogue",
      description = "CU01, BF03. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Page d'UE")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ues")
  Page<ElementCatalogueVue> listerUes(@ParameterObject Pageable page) {
    return service.listerUes(page);
  }

  @Operation(
      summary = "Lire une UE du catalogue",
      description = "CU01, BF03. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "UE trouvée",
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : UE inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ues/{ueId}")
  ElementCatalogueVue lireUe(
      @Parameter(description = "Identifiant de l'UE", example = "301")
          @PathVariable Long ueId) {
    return service.lireUe(ueId);
  }

  @Operation(
      summary = "Ajouter une UE au catalogue",
      description = "CU01, BF03. Le code est unique dans l'école. Permission : "
          + "REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "UE créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_UE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ues")
  ResponseEntity<ElementCatalogueVue> creerUe(
      @Valid @RequestBody CodeLibelleRequete requete) {
    ElementCatalogueVue element = service.creerUe(requete.code(), requete.libelle());
    return cree(element.id(), element);
  }

  @Operation(
      summary = "Modifier une UE du catalogue",
      description = "CU01, BF03. Code et libellé. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "UE modifiée",
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : UE inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_UE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/ues/{ueId}")
  ElementCatalogueVue modifierUe(
      @Parameter(description = "Identifiant de l'UE", example = "301")
          @PathVariable Long ueId,
      @Valid @RequestBody CodeLibelleRequete requete) {
    return service.modifierUe(ueId, requete.code(), requete.libelle());
  }

  @Operation(
      summary = "Lister les EC du catalogue",
      description = "CU01, BF03. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Page d'EC")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ecs")
  Page<ElementCatalogueVue> listerEcs(@ParameterObject Pageable page) {
    return service.listerEcs(page);
  }

  @Operation(
      summary = "Lire un EC du catalogue",
      description = "CU01, BF03. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "EC trouvé",
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : EC inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ecs/{ecId}")
  ElementCatalogueVue lireEc(
      @Parameter(description = "Identifiant de l'EC", example = "351")
          @PathVariable Long ecId) {
    return service.lireEc(ecId);
  }

  @Operation(
      summary = "Ajouter un EC au catalogue",
      description = "CU01, BF03. Le code est unique dans l'école. Permission : "
          + "REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "EC créé",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_EC_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecs")
  ResponseEntity<ElementCatalogueVue> creerEc(
      @Valid @RequestBody CodeLibelleRequete requete) {
    ElementCatalogueVue element = service.creerEc(requete.code(), requete.libelle());
    return cree(element.id(), element);
  }

  @Operation(
      summary = "Modifier un EC du catalogue",
      description = "CU01, BF03. Code et libellé. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "EC modifié",
      content = @Content(schema = @Schema(implementation = ElementCatalogueVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : EC inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_EC_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/ecs/{ecId}")
  ElementCatalogueVue modifierEc(
      @Parameter(description = "Identifiant de l'EC", example = "351")
          @PathVariable Long ecId,
      @Valid @RequestBody CodeLibelleRequete requete) {
    return service.modifierEc(ecId, requete.code(), requete.libelle());
  }

  /** Réponse 201 avec l'URI de l'objet créé, sous la route courante. */
  private static <T> ResponseEntity<T> cree(Long id, T corps) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(id).toUri();
    return ResponseEntity.created(emplacement).body(corps);
  }
}
