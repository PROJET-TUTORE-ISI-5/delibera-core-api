package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.MaquetteService;
import com.delibera.referentiel.service.VuesReferentiel.DonneesMaquette;
import com.delibera.referentiel.service.VuesReferentiel.MaquetteVue;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Maquette de chaque année : UE programmées, enseignements, types d'évaluation (CU01, BF03).
 *
 * <p>Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class MaquetteController {

  private final MaquetteService service;

  MaquetteController(MaquetteService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister la maquette",
      description = "CU01, BF03. UE programmées avec leurs enseignements, crédits et "
          + "types d'évaluation ; filtres optionnels par année et par niveau. "
          + "Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "UE programmées")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/maquettes")
  List<MaquetteVue> lister(
      @Parameter(description = "Limiter à une année", example = "1")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Limiter à un niveau", example = "153")
          @RequestParam(required = false) Long niveauId) {
    return service.lister(anneeId, niveauId);
  }

  @Operation(
      summary = "Lire une UE de la maquette",
      description = "CU01, BF03. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "UE programmée",
      content = @Content(schema = @Schema(implementation = MaquetteVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : maquette inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/maquettes/{maquetteId}")
  MaquetteVue lire(
      @Parameter(description = "Identifiant de la maquette", example = "401")
          @PathVariable Long maquetteId) {
    return service.lire(maquetteId);
  }

  @Operation(
      summary = "Programmer une UE dans la maquette",
      description = "CU01, BF03. Niveau, semestre (donc année), filières qui couvrent "
          + "le niveau, spécialités éventuelles, enseignements : un EC au plus "
          + "une fois, des crédits positifs, des évaluations CC, TP et SN qui "
          + "totalisent 100 %. Les crédits de l'UE sont la somme de ceux des "
          + "enseignements. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "UE programmée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = MaquetteVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : UE, EC, niveau, semestre, filière ou "
          + "spécialité inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "MAQUETTE_DEJA_DEFINIE : UE déjà programmée à ce niveau et à ce "
          + "semestre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, FILIERES_OBLIGATOIRES, "
          + "FILIERE_NE_COUVRE_PAS_NIVEAU, SPECIALITE_HORS_FILIERE, "
          + "ENSEIGNEMENTS_OBLIGATOIRES, EC_EN_DOUBLE, CREDITS_INVALIDES, "
          + "TYPES_EVALUATION_OBLIGATOIRES, LIBELLE_EVALUATION_EN_DOUBLE, "
          + "POURCENTAGE_INVALIDE, POURCENTAGES_INVALIDES",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/maquettes")
  ResponseEntity<MaquetteVue> creer(@Valid @RequestBody DonneesMaquette requete) {
    MaquetteVue maquette = service.creer(requete);
    return cree(maquette.id(), maquette);
  }

  @Operation(
      summary = "Remplacer une UE de la maquette",
      description = "CU01, BF03. Remplace tout ; un enseignement du même EC et un type "
          + "d'évaluation du même libellé gardent leur identifiant. Une année "
          + "clôturée ou archivée ne change plus. Permission : "
          + "REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "UE remplacée",
      content = @Content(schema = @Schema(implementation = MaquetteVue.class)))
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
      description = "RESSOURCE_INTROUVABLE : maquette, UE, EC, niveau, semestre, "
          + "filière ou spécialité inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "MAQUETTE_DEJA_DEFINIE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, FILIERES_OBLIGATOIRES, "
          + "FILIERE_NE_COUVRE_PAS_NIVEAU, SPECIALITE_HORS_FILIERE, "
          + "ENSEIGNEMENTS_OBLIGATOIRES, EC_EN_DOUBLE, CREDITS_INVALIDES, "
          + "TYPES_EVALUATION_OBLIGATOIRES, LIBELLE_EVALUATION_EN_DOUBLE, "
          + "POURCENTAGE_INVALIDE, POURCENTAGES_INVALIDES",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/maquettes/{maquetteId}")
  MaquetteVue modifier(
      @Parameter(description = "Identifiant de la maquette", example = "401")
          @PathVariable Long maquetteId,
      @Valid @RequestBody DonneesMaquette requete) {
    return service.modifier(maquetteId, requete);
  }

  @Operation(
      summary = "Retirer une UE de la maquette",
      description = "CU01, BF03. Avec ses enseignements et types d'évaluation. Une "
          + "année clôturée ou archivée ne change plus ; le refus en présence "
          + "d'inscriptions viendra avec M6. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "204", description = "UE retirée")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : maquette inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/maquettes/{maquetteId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void supprimer(
      @Parameter(description = "Identifiant de la maquette", example = "401")
          @PathVariable Long maquetteId) {
    service.supprimer(maquetteId);
  }

  /** Réponse 201 avec l'URI de l'objet créé, sous la route courante. */
  private static <T> ResponseEntity<T> cree(Long id, T corps) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(id).toUri();
    return ResponseEntity.created(emplacement).body(corps);
  }
}
