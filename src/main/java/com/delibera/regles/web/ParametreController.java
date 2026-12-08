package com.delibera.regles.web;

import static com.delibera.regles.web.DocumentationRegles.PROBLEME;
import static com.delibera.regles.web.DocumentationRegles.TAG;
import static com.delibera.regles.web.DocumentationRegles.TAG_DESCRIPTION;

import com.delibera.regles.service.ParametreService;
import com.delibera.regles.service.VuesRegles.DonneesParametres;
import com.delibera.regles.service.VuesRegles.DonneesReglages;
import com.delibera.regles.service.VuesRegles.JeuParametresVue;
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

/** Jeux de paramètres de délibération (CU13, BF17) : brouillons, versions, activation. */
@RestController
@RequestMapping("/api/v1/parametres-deliberation")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class ParametreController {

  private final ParametreService service;

  ParametreController(ParametreService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les jeux de paramètres",
      description = "CU13. Tous les jeux de l'école, toutes années et toutes versions, avec les "
          + "niveaux que chaque jeu actif couvre réellement (A2). Permission : PARAM_GERER.")
  @ApiResponse(responseCode = "200", description = "Page de jeux de paramètres")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<JeuParametresVue> lister(@ParameterObject Pageable page) {
    return service.lister(page);
  }

  @Operation(
      summary = "Lire le jeu applicable à un niveau",
      description = "A2, CU13. Jeu actif le plus précis pour le niveau et l'année : niveau, puis "
          + "cycle, puis école. Permission : PARAM_GERER ou PREDELIB_LANCER.")
  @ApiResponse(responseCode = "200", description = "Jeu applicable",
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER ou PREDELIB_LANCER "
          + "absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : niveau inconnu dans "
          + "l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "AUCUN_PARAMETRE_ACTIF : aucun jeu actif ne "
          + "couvre le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/applicable")
  JeuParametresVue applicable(
      @Parameter(description = "Année académique", example = "51") @RequestParam Long anneeId,
      @Parameter(description = "Niveau de l'étudiant", example = "151")
          @RequestParam Long niveauId) {
    return service.applicable(anneeId, niveauId);
  }

  @Operation(
      summary = "Lire une version de jeu de paramètres",
      description = "CU13. Permission : PARAM_GERER.")
  @ApiResponse(responseCode = "200", description = "Jeu trouvé",
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : jeu inconnu dans "
          + "l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{jeuId}")
  JeuParametresVue lire(
      @Parameter(description = "Identifiant du jeu", example = "1301") @PathVariable Long jeuId) {
    return service.lire(jeuId);
  }

  @Operation(
      summary = "Créer un jeu de paramètres",
      description = "CU13. Brouillon de la version 1 pour une année et une portée (école, cycle "
          + "ou niveau). Note éliminatoire inférieure à la note de validation. Permission : "
          + "PARAM_GERER.")
  @ApiResponse(responseCode = "201", description = "Brouillon créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la version créée"),
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : année, cycle ou "
          + "niveau inconnus dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PORTEE_DEJA_COUVERTE : un jeu existe déjà "
          + "pour cette année et cette portée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "PORTEE_INVALIDE, NOTE_ELIMINATOIRE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<JeuParametresVue> creer(@Valid @RequestBody DonneesParametres donnees) {
    return cree(service.creer(donnees));
  }

  @Operation(
      summary = "Modifier un jeu de paramètres",
      description = "CU13. Remplace les réglages d'un brouillon ou d'un jeu actif qu'aucune "
          + "délibération n'a figé ; l'année et la portée ne changent pas. Permission : "
          + "PARAM_GERER.")
  @ApiResponse(responseCode = "200", description = "Jeu modifié",
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PARAMETRES_NON_MODIFIABLES : version "
          + "archivée ou figée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "NOTE_ELIMINATOIRE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/{jeuId}")
  JeuParametresVue modifier(
      @Parameter(description = "Identifiant du jeu", example = "1301") @PathVariable Long jeuId,
      @Valid @RequestBody DonneesParametres donnees) {
    return service.modifier(jeuId, donnees);
  }

  @Operation(
      summary = "Créer une nouvelle version d'un jeu",
      description = "CU13. Brouillon de la version suivante, même année et même portée ; la "
          + "version source reste liée aux délibérations qui l'ont figée. Permission : "
          + "PARAM_GERER.")
  @ApiResponse(responseCode = "201", description = "Brouillon de la nouvelle version créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la version créée"),
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "BROUILLON_EXISTANT : le jeu a déjà un "
          + "brouillon",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "NOTE_ELIMINATOIRE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{jeuId}/nouvelle-version")
  ResponseEntity<JeuParametresVue> nouvelleVersion(
      @Parameter(description = "Identifiant de la version source", example = "1301")
          @PathVariable Long jeuId,
      @Valid @RequestBody DonneesReglages donnees) {
    return cree(service.nouvelleVersion(jeuId, donnees));
  }

  @Operation(
      summary = "Activer une version de jeu",
      description = "CU13. Active le brouillon ; le jeu actif de même année et même portée est "
          + "archivé. Permission : PARAM_GERER.")
  @ApiResponse(responseCode = "200", description = "Version activée",
      content = @Content(schema = @Schema(implementation = JeuParametresVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PARAM_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PARAMETRES_NON_ACTIVABLES : la version n'est "
          + "pas un brouillon",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{jeuId}/activation")
  JeuParametresVue activer(
      @Parameter(description = "Identifiant du brouillon", example = "1301")
          @PathVariable Long jeuId) {
    return service.activer(jeuId);
  }

  private static ResponseEntity<JeuParametresVue> cree(JeuParametresVue jeu) {
    URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/api/v1/parametres-deliberation/{id}").buildAndExpand(jeu.id()).toUri();
    return ResponseEntity.created(uri).body(jeu);
  }
}
