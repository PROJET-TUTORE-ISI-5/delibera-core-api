package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.ClasseService;
import com.delibera.referentiel.service.VuesReferentiel.ClasseVue;
import com.delibera.referentiel.service.VuesReferentiel.DonneesClasse;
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
 * Classes des années de l'école (CU01).
 *
 * <p>Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class ClasseController {

  private final ClasseService service;

  ClasseController(ClasseService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les classes",
      description = "CU01. Filtres optionnels par année et par niveau. Permission : "
          + "authentifié.")
  @ApiResponse(responseCode = "200", description = "Page de classes")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/classes")
  Page<ClasseVue> lister(
      @Parameter(description = "Limiter aux classes d'une année", example = "1")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Limiter aux classes d'un niveau", example = "153")
          @RequestParam(required = false) Long niveauId,
      @ParameterObject Pageable page) {
    return service.lister(anneeId, niveauId, page);
  }

  @Operation(
      summary = "Lire une classe",
      description = "CU01. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Classe trouvée",
      content = @Content(schema = @Schema(implementation = ClasseVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : classe inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/classes/{classeId}")
  ClasseVue lire(
      @Parameter(description = "Identifiant de la classe", example = "201")
          @PathVariable Long classeId) {
    return service.lire(classeId);
  }

  @Operation(
      summary = "Créer une classe",
      description = "CU01. La filière couvre le niveau, la spécialité éventuelle "
          + "appartient à la filière, le libellé est unique dans l'année. "
          + "Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Classe créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = ClasseVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : année, niveau, filière ou spécialité "
          + "inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "LIBELLE_CLASSE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, FILIERE_NE_COUVRE_PAS_NIVEAU, "
          + "SPECIALITE_HORS_FILIERE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/classes")
  ResponseEntity<ClasseVue> creer(@Valid @RequestBody DonneesClasse requete) {
    ClasseVue classe = service.creer(requete);
    return cree(classe.id(), classe);
  }

  @Operation(
      summary = "Remplacer une classe",
      description = "CU01. L'année ne change pas (anneeId est ignoré). Permission : "
          + "REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Classe remplacée",
      content = @Content(schema = @Schema(implementation = ClasseVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : classe, niveau, filière ou spécialité "
          + "inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "LIBELLE_CLASSE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, FILIERE_NE_COUVRE_PAS_NIVEAU, "
          + "SPECIALITE_HORS_FILIERE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/classes/{classeId}")
  ClasseVue modifier(
      @Parameter(description = "Identifiant de la classe", example = "201")
          @PathVariable Long classeId,
      @Valid @RequestBody DonneesClasse requete) {
    return service.modifier(classeId, requete);
  }

  /** Réponse 201 avec l'URI de l'objet créé, sous la route courante. */
  private static <T> ResponseEntity<T> cree(Long id, T corps) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(id).toUri();
    return ResponseEntity.created(emplacement).body(corps);
  }
}
