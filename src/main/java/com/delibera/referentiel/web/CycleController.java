package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.CycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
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
 * Routes de gestion des cycles (CU01, décision 0002). La lecture est ouverte à tout utilisateur de
 * l'école ; l'écriture exige {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1/cycles")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class CycleController {

  private final CycleService cycles;
  private final CycleMapper mapper;

  CycleController(CycleService cycles, CycleMapper mapper) {
    this.cycles = cycles;
    this.mapper = mapper;
  }

  @Operation(
      summary = "Lister les cycles de l'école",
      description = "CU01. Permission : authentifié (tout utilisateur de l'école).")
  @ApiResponse(responseCode = "200", description = "Page de cycles")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<CycleResponse> lister(@ParameterObject Pageable page) {
    return cycles.lister(page).map(mapper::versReponse);
  }

  @Operation(
      summary = "Lire un cycle",
      description = "CU01. Permission : authentifié (tout utilisateur de l'école).")
  @ApiResponse(responseCode = "200", description = "Cycle trouvé",
      content = @Content(schema = @Schema(implementation = CycleResponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : cycle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{cycleId}")
  CycleResponse lire(
      @Parameter(description = "Identifiant du cycle", example = "51") @PathVariable Long cycleId) {
    return mapper.versReponse(cycles.lire(cycleId));
  }

  @Operation(
      summary = "Créer un cycle",
      description = "CU01. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Cycle créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI du cycle créé"),
      content = @Content(schema = @Schema(implementation = CycleResponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_CYCLE_DEJA_UTILISE : code déjà utilisé dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<CycleResponse> creer(@Valid @RequestBody EnregistrerCycleRequest requete) {
    CycleResponse reponse = mapper.versReponse(cycles.creer(requete.code(), requete.libelle()));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(reponse.id())
        .toUri();
    return ResponseEntity.created(emplacement).body(reponse);
  }

  @Operation(
      summary = "Remplacer un cycle",
      description = "CU01. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Cycle mis à jour",
      content = @Content(schema = @Schema(implementation = CycleResponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : cycle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_CYCLE_DEJA_UTILISE : code déjà utilisé dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/{cycleId}")
  CycleResponse modifier(
      @Parameter(description = "Identifiant du cycle", example = "51") @PathVariable Long cycleId,
      @Valid @RequestBody EnregistrerCycleRequest requete) {
    return mapper.versReponse(cycles.modifier(cycleId, requete.code(), requete.libelle()));
  }
}
