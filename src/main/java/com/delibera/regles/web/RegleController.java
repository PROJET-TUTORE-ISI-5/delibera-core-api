package com.delibera.regles.web;

import static com.delibera.regles.web.DocumentationRegles.PROBLEME;
import static com.delibera.regles.web.DocumentationRegles.TAG;
import static com.delibera.regles.web.DocumentationRegles.TAG_DESCRIPTION;

import com.delibera.regles.service.RegleService;
import com.delibera.regles.service.VuesRegles.DonneesRegle;
import com.delibera.regles.service.VuesRegles.DonneesVersionRegle;
import com.delibera.regles.service.VuesRegles.ReglePassageVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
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
 * Règles de passage (CU02, BF04) : brouillons, versions, activation.
 *
 * <p>Lecture : {@code REGLE_GERER} ou {@code DOSSIER_CONSULTER} ; écriture :
 * {@code REGLE_GERER} sur le niveau de départ (A8).
 */
@RestController
@RequestMapping("/api/v1/regles-passage")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class RegleController {

  private final RegleService service;

  RegleController(RegleService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les règles de passage",
      description = "CU02. Toutes les versions de toutes les règles de l'école, avec leurs "
          + "conditions. Permission : REGLE_GERER ou DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Page de versions de règles")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER ou DOSSIER_CONSULTER "
          + "absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<ReglePassageVue> lister(@ParameterObject Pageable page) {
    return service.lister(page);
  }

  @Operation(
      summary = "Lire une version de règle de passage",
      description = "CU02. Avec ses conditions et son niveau d'arrivée. Permission : REGLE_GERER "
          + "ou DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Version trouvée",
      content = @Content(schema = @Schema(implementation = ReglePassageVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER ou DOSSIER_CONSULTER "
          + "absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : version inconnue "
          + "dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{regleId}")
  ReglePassageVue lire(
      @Parameter(description = "Identifiant de la version", example = "1101")
          @PathVariable Long regleId) {
    return service.lire(regleId);
  }

  @Operation(
      summary = "Lister les versions d'une règle",
      description = "CU02. De la plus récente à la plus ancienne (T09). Permission : REGLE_GERER "
          + "ou DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Versions de la règle",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = ReglePassageVue.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER ou DOSSIER_CONSULTER "
          + "absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : code inconnu dans "
          + "l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{code}/versions")
  List<ReglePassageVue> versions(
      @Parameter(description = "Code de la règle", example = "ING-N3-N4")
          @PathVariable String code) {
    return service.versions(code);
  }

  @Operation(
      summary = "Créer une règle de passage",
      description = "CU02. Brouillon de la version 1 : portée (niveau de départ, filière ou "
          + "spécialité), conditions combinées en ET ou en OU, seuil limite des conditions "
          + "dérogeables. Permission : REGLE_GERER sur le niveau de départ.")
  @ApiResponse(responseCode = "201", description = "Brouillon créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la version créée"),
      content = @Content(schema = @Schema(implementation = ReglePassageVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : niveau, filière, "
          + "spécialité ou UE inconnus dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "CODE_REGLE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CONDITIONS_OBLIGATOIRES, "
          + "CONDITION_INCOMPLETE, SEUIL_LIMITE_SANS_DEROGATION, SEUIL_LIMITE_INVALIDE, "
          + "FILIERE_NE_COUVRE_PAS_NIVEAU, SPECIALITE_HORS_FILIERE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<ReglePassageVue> creer(@Valid @RequestBody DonneesRegle donnees) {
    return cree(service.creer(donnees));
  }

  @Operation(
      summary = "Modifier un brouillon de règle",
      description = "CU02. Remplace le contenu ; le code et la portée ne changent que sur une "
          + "version 1. Une version active ou archivée ne se modifie pas : créer une nouvelle "
          + "version. Permission : REGLE_GERER sur le niveau de départ.")
  @ApiResponse(responseCode = "200", description = "Brouillon modifié",
      content = @Content(schema = @Schema(implementation = ReglePassageVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "REGLE_NON_MODIFIABLE, CODE_REGLE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CONDITIONS_OBLIGATOIRES, "
          + "CONDITION_INCOMPLETE, SEUIL_LIMITE_SANS_DEROGATION, SEUIL_LIMITE_INVALIDE, "
          + "FILIERE_NE_COUVRE_PAS_NIVEAU, SPECIALITE_HORS_FILIERE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/{regleId}")
  ReglePassageVue modifier(
      @Parameter(description = "Identifiant du brouillon", example = "1101")
          @PathVariable Long regleId,
      @Valid @RequestBody DonneesRegle donnees) {
    return service.modifier(regleId, donnees);
  }

  @Operation(
      summary = "Créer une nouvelle version d'une règle",
      description = "CU02, T09. Brouillon de la version suivante, même code et même portée ; la "
          + "version source reste liée aux délibérations passées. Permission : REGLE_GERER sur "
          + "le niveau de départ.")
  @ApiResponse(responseCode = "201", description = "Brouillon de la nouvelle version créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la version créée"),
      content = @Content(schema = @Schema(implementation = ReglePassageVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "BROUILLON_EXISTANT : la règle a déjà un "
          + "brouillon",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CONDITIONS_OBLIGATOIRES, "
          + "CONDITION_INCOMPLETE, SEUIL_LIMITE_SANS_DEROGATION, SEUIL_LIMITE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{regleId}/nouvelle-version")
  ResponseEntity<ReglePassageVue> nouvelleVersion(
      @Parameter(description = "Identifiant de la version source", example = "1101")
          @PathVariable Long regleId,
      @Valid @RequestBody DonneesVersionRegle donnees) {
    return cree(service.nouvelleVersion(regleId, donnees));
  }

  @Operation(
      summary = "Activer une version de règle",
      description = "CU02. Active le brouillon ; la règle active de même portée (niveau, "
          + "filière, spécialité) est archivée. Permission : REGLE_GERER sur le niveau de départ.")
  @ApiResponse(responseCode = "200", description = "Version activée",
      content = @Content(schema = @Schema(implementation = ReglePassageVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission REGLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "REGLE_NON_ACTIVABLE : la version n'est pas "
          + "un brouillon",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{regleId}/activation")
  ReglePassageVue activer(
      @Parameter(description = "Identifiant du brouillon", example = "1101")
          @PathVariable Long regleId) {
    return service.activer(regleId);
  }

  private static ResponseEntity<ReglePassageVue> cree(ReglePassageVue regle) {
    URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/api/v1/regles-passage/{id}").buildAndExpand(regle.id()).toUri();
    return ResponseEntity.created(uri).body(regle);
  }
}
