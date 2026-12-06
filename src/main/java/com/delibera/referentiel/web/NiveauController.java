package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.NiveauService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Routes de gestion des niveaux et de leur chaîne de niveaux suivants (CU01, décision 0002).
 * Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1/niveaux")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class NiveauController {

  private final NiveauService niveaux;
  private final NiveauMapper mapper;

  NiveauController(NiveauService niveaux, NiveauMapper mapper) {
    this.niveaux = niveaux;
    this.mapper = mapper;
  }

  @Operation(
      summary = "Lister les niveaux de l'école",
      description = "CU01. Filtre optionnel par cycle. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Page de niveaux")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<NiveauResponse> lister(
      @Parameter(description = "Limiter aux niveaux d'un cycle", example = "51")
          @RequestParam(required = false) Long cycleId,
      @ParameterObject Pageable page) {
    return niveaux.lister(cycleId, page).map(mapper::versReponse);
  }

  @Operation(
      summary = "Lire un niveau",
      description = "CU01. Inclut le cycle et le niveau suivant. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Niveau trouvé",
      content = @Content(schema = @Schema(implementation = NiveauResponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : niveau inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{niveauId}")
  NiveauResponse lire(
      @Parameter(description = "Identifiant du niveau", example = "151")
          @PathVariable Long niveauId) {
    return mapper.versReponse(niveaux.lire(niveauId));
  }

  @Operation(
      summary = "Créer un niveau",
      description = "CU01. Permission : REFERENTIEL_GERER. La chaîne des niveaux suivants ne forme "
          + "pas de boucle.")
  @ApiResponse(responseCode = "201", description = "Niveau créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI du niveau créé"),
      content = @Content(schema = @Schema(implementation = NiveauResponse.class)))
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
      description = "RESSOURCE_INTROUVABLE : cycle ou niveau suivant inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_NIVEAU_DEJA_UTILISE ou NIVEAU_DEJA_PRECEDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "CHAINE_NIVEAUX_EN_BOUCLE : la chaîne des niveaux suivants bouclerait",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<NiveauResponse> creer(@Valid @RequestBody EnregistrerNiveauRequest requete) {
    NiveauResponse reponse = mapper.versReponse(niveaux.creer(mapper.versDonnees(requete)));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(reponse.id())
        .toUri();
    return ResponseEntity.created(emplacement).body(reponse);
  }

  @Operation(
      summary = "Remplacer un niveau",
      description = "CU01. Permission : REFERENTIEL_GERER. Remplace aussi le niveau suivant.")
  @ApiResponse(responseCode = "200", description = "Niveau mis à jour",
      content = @Content(schema = @Schema(implementation = NiveauResponse.class)))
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
      description = "RESSOURCE_INTROUVABLE : niveau, cycle ou niveau suivant inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_NIVEAU_DEJA_UTILISE ou NIVEAU_DEJA_PRECEDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "CHAINE_NIVEAUX_EN_BOUCLE : la chaîne des niveaux suivants bouclerait",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/{niveauId}")
  NiveauResponse modifier(
      @Parameter(description = "Identifiant du niveau", example = "151")
          @PathVariable Long niveauId,
      @Valid @RequestBody EnregistrerNiveauRequest requete) {
    return mapper.versReponse(niveaux.modifier(niveauId, mapper.versDonnees(requete)));
  }
}
