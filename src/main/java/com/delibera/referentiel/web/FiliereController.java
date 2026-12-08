package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.FiliereService;
import com.delibera.referentiel.service.VuesReferentiel.FiliereVue;
import com.delibera.referentiel.service.VuesReferentiel.SpecialiteVue;
import com.delibera.referentiel.web.RequetesReferentiel.CodeLibelleRequete;
import com.delibera.referentiel.web.RequetesReferentiel.CreerFiliereRequete;
import com.delibera.referentiel.web.RequetesReferentiel.CreerSpecialiteRequete;
import com.delibera.referentiel.web.RequetesReferentiel.NiveauxRequete;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Filières, niveaux couverts et spécialités (CU01, BF02).
 *
 * <p>Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class FiliereController {

  private final FiliereService service;

  FiliereController(FiliereService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les filières",
      description = "CU01, BF02. Filtre optionnel par cycle. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Page de filières")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/filieres")
  Page<FiliereVue> lister(
      @Parameter(description = "Limiter aux filières d'un cycle", example = "51")
          @RequestParam(required = false) Long cycleId,
      @ParameterObject Pageable page) {
    return service.lister(cycleId, page);
  }

  @Operation(
      summary = "Lire une filière",
      description = "CU01, BF02. Avec son cycle et les niveaux qu'elle couvre. "
          + "Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Filière trouvée",
      content = @Content(schema = @Schema(implementation = FiliereVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : filière inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/filieres/{filiereId}")
  FiliereVue lire(
      @Parameter(description = "Identifiant de la filière", example = "101")
          @PathVariable Long filiereId) {
    return service.lire(filiereId);
  }

  @Operation(
      summary = "Créer une filière",
      description = "CU01, BF02. Elle couvre au moins un niveau, tous de son cycle. "
          + "Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Filière créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = FiliereVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : cycle ou niveau inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_FILIERE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "NIVEAUX_OBLIGATOIRES, NIVEAU_HORS_CYCLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/filieres")
  ResponseEntity<FiliereVue> creer(@Valid @RequestBody CreerFiliereRequete requete) {
    FiliereVue filiere = service.creer(requete.code(), requete.libelle(),
        requete.cycleId(), requete.niveauIds());
    return cree(filiere.id(), filiere);
  }

  @Operation(
      summary = "Modifier une filière",
      description = "CU01, BF02. Code et libellé ; le cycle ne change pas. Permission : "
          + "REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Filière modifiée",
      content = @Content(schema = @Schema(implementation = FiliereVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : filière inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_FILIERE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/filieres/{filiereId}")
  FiliereVue modifier(
      @Parameter(description = "Identifiant de la filière", example = "101")
          @PathVariable Long filiereId,
      @Valid @RequestBody CodeLibelleRequete requete) {
    return service.modifier(filiereId, requete.code(), requete.libelle());
  }

  @Operation(
      summary = "Remplacer les niveaux couverts par une filière",
      description = "CU01, BF02. Tous du cycle de la filière ; un niveau encore utilisé "
          + "par une classe ou une maquette de la filière ne peut pas être "
          + "retiré. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Niveaux remplacés",
      content = @Content(schema = @Schema(implementation = FiliereVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : filière ou niveau inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "NIVEAU_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "NIVEAUX_OBLIGATOIRES, NIVEAU_HORS_CYCLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/filieres/{filiereId}/niveaux")
  FiliereVue definirNiveaux(
      @Parameter(description = "Identifiant de la filière", example = "101")
          @PathVariable Long filiereId,
      @Valid @RequestBody NiveauxRequete requete) {
    return service.definirNiveaux(filiereId, requete.niveauIds());
  }

  @Operation(
      summary = "Lister les spécialités",
      description = "CU01, BF02. Filtre optionnel par filière. Permission : "
          + "authentifié.")
  @ApiResponse(responseCode = "200", description = "Page de spécialités")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/specialites")
  Page<SpecialiteVue> listerSpecialites(
      @Parameter(description = "Limiter aux spécialités d'une filière", example = "101")
          @RequestParam(required = false) Long filiereId,
      @ParameterObject Pageable page) {
    return service.listerSpecialites(filiereId, page);
  }

  @Operation(
      summary = "Lire une spécialité",
      description = "CU01, BF02. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Spécialité trouvée",
      content = @Content(schema = @Schema(implementation = SpecialiteVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : spécialité inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/specialites/{specialiteId}")
  SpecialiteVue lireSpecialite(
      @Parameter(description = "Identifiant de la spécialité", example = "151")
          @PathVariable Long specialiteId) {
    return service.lireSpecialite(specialiteId);
  }

  @Operation(
      summary = "Créer une spécialité",
      description = "CU01, BF02. Dans une filière, qui ne change plus ensuite. "
          + "Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Spécialité créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = SpecialiteVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : filière inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_SPECIALITE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/specialites")
  ResponseEntity<SpecialiteVue> creerSpecialite(
      @Valid @RequestBody CreerSpecialiteRequete requete) {
    SpecialiteVue specialite = service.creerSpecialite(requete.filiereId(),
        requete.code(), requete.libelle());
    return cree(specialite.id(), specialite);
  }

  @Operation(
      summary = "Modifier une spécialité",
      description = "CU01, BF02. Code et libellé ; la filière ne change pas. Permission "
          + ": REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Spécialité modifiée",
      content = @Content(schema = @Schema(implementation = SpecialiteVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : spécialité inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_SPECIALITE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/specialites/{specialiteId}")
  SpecialiteVue modifierSpecialite(
      @Parameter(description = "Identifiant de la spécialité", example = "151")
          @PathVariable Long specialiteId,
      @Valid @RequestBody CodeLibelleRequete requete) {
    return service.modifierSpecialite(specialiteId, requete.code(),
        requete.libelle());
  }

  /** Réponse 201 avec l'URI de l'objet créé, sous la route courante. */
  private static <T> ResponseEntity<T> cree(Long id, T corps) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(id).toUri();
    return ResponseEntity.created(emplacement).body(corps);
  }
}
