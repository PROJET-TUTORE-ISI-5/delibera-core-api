package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.DeliberationService;
import com.delibera.deliberation.service.DeliberationVue;
import com.delibera.deliberation.service.RapportPreDeliberation;
import com.delibera.deliberation.service.SituationVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Délibérations : création, pré-délibération, consultation (CU04). */
@RestController
@RequestMapping("/api/v1/deliberations")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class DeliberationController {

  private final DeliberationService service;

  DeliberationController(DeliberationService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les délibérations",
      description = "Délibérations de l'école que l'utilisateur peut consulter "
          + "(DOSSIER_CONSULTER sur leur niveau), l'année la plus récente d'abord, puis par "
          + "niveau. Filtres facultatifs.")
  @ApiResponse(responseCode = "200", description = "Délibérations")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DOSSIER_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  List<DeliberationVue> lister(
      @Parameter(description = "Année académique", example = "51")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Niveau", example = "11")
          @RequestParam(required = false) Long niveauId,
      @Parameter(description = "Statut") @RequestParam(required = false)
          StatutDeliberation statut) {
    return service.lister(anneeId, niveauId, statut);
  }

  @Operation(
      summary = "Créer une délibération",
      description = "Délibération d'une année ouverte et d'un niveau, au statut "
          + "EN_PREPARATION ; une seule par année et par niveau (décision 0019). Permission : "
          + "PREDELIB_LANCER sur le niveau (A8). Journal : DELIBERATION_CREEE.")
  @ApiResponse(responseCode = "201", description = "Délibération créée",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "400", description = "Année ou niveau absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : année ou niveau "
          + "inconnus dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "DELIBERATION_EXISTANTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ANNEE_NON_OUVERTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<DeliberationVue> creer(@Valid @RequestBody CreationRequete requete) {
    DeliberationVue vue = service.creer(requete.anneeId(), requete.niveauId());
    return ResponseEntity.created(URI.create("/api/v1/deliberations/" + vue.id())).body(vue);
  }

  @Operation(
      summary = "Lire une délibération",
      description = "Statut, dates et versions figées des paramètres et des règles. "
          + "Permission : DOSSIER_CONSULTER sur le niveau (A8).")
  @ApiResponse(responseCode = "200", description = "Délibération",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}")
  DeliberationVue lire(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.lire(deliberationId);
  }

  @Operation(
      summary = "Lancer la pré-délibération",
      description = "Fige au premier lancement le jeu de paramètres et les règles actives du "
          + "niveau (T09), calcule la situation de chaque inscrit (M6) et l'enregistre comme "
          + "nouvelle version en vigueur, par lots de 50 (A1). Un étudiant qu'aucune règle ne "
          + "couvre est signalé, sans situation. Relançable tant que la séance n'est pas "
          + "ouverte (notes de rattrapage). Permission : PREDELIB_LANCER sur le niveau (A8). "
          + "Journal : PRE_DELIBERATION.")
  @ApiResponse(responseCode = "200", description = "Résultat du lancement",
      content = @Content(schema = @Schema(implementation = RapportPreDeliberation.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "AUCUN_PARAMETRE_ACTIF, "
          + "DELIBERATION_NON_MODIFIABLE (clôturée) ou TRANSITION_INTERDITE (séance ouverte)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/pre-deliberation")
  RapportPreDeliberation lancer(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.lancerPreDeliberation(deliberationId);
  }

  @Operation(
      summary = "Lister les situations en vigueur",
      description = "Situation en vigueur de chaque étudiant, avec sa proposition et son "
          + "explication, filtrée par état proposé. Permission : DOSSIER_CONSULTER sur le "
          + "niveau (A8).")
  @ApiResponse(responseCode = "200", description = "Situations")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/situations")
  List<SituationVue> situations(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId,
      @Parameter(description = "État proposé") @RequestParam(required = false)
          EtatDecision etat) {
    return service.situations(deliberationId, etat);
  }

  @Schema(description = "Délibération à créer")
  record CreationRequete(
      @Schema(description = "Année académique ouverte", example = "51")
          @NotNull(message = "L'année est obligatoire.") Long anneeId,
      @Schema(description = "Niveau", example = "11")
          @NotNull(message = "Le niveau est obligatoire.") Long niveauId) {}
}
