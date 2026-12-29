package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;
import com.delibera.deliberation.service.SimulationDeliberation;
import com.delibera.deliberation.service.SimulationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Simulation des seuils de la règle de passage pendant la séance (décision 0047). */
@RestController
@RequestMapping("/api/v1/deliberations")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class SimulationController {

  private final SimulationService service;

  SimulationController(SimulationService service) {
    this.service = service;
  }

  @Operation(
      summary = "Règles simulables et propositions actuelles",
      description = "Conditions des règles figées (identifiant à reprendre dans une "
          + "simulation) et effectifs actuels par état ; rien ne change. Séance ouverte ou "
          + "délibération rouverte. Permission : DOSSIER_CONSULTER. Décision 0047.")
  @ApiResponse(responseCode = "200", description = "Règles et propositions actuelles",
      content = @Content(schema = @Schema(implementation = SimulationDeliberation.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou hors du périmètre et "
          + "du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE (hors séance)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/simulation")
  SimulationDeliberation lire(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.simuler(deliberationId, List.of());
  }

  @Operation(
      summary = "Simuler des seuils de la règle de passage",
      description = "Réévalue les propositions des situations en vigueur avec d'autres seuils "
          + "(valeur et seuil limite de conditions des règles figées), sans recalcul des notes "
          + "ni enregistrement : effectifs par état avant et après, étudiants dont la "
          + "proposition change. Les décisions du jury ne changent pas. Séance ouverte ou "
          + "délibération rouverte. Permission : DOSSIER_CONSULTER (jury par ses droits de "
          + "jury). Décision 0047.")
  @ApiResponse(responseCode = "200", description = "Résultat de la simulation",
      content = @Content(schema = @Schema(implementation = SimulationDeliberation.class)))
  @ApiResponse(responseCode = "400", description = "Corps invalide",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou hors du périmètre et "
          + "du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE (hors séance), "
          + "CONDITION_INCONNUE, SEUIL_LIMITE_INVALIDE ou SEUIL_LIMITE_SANS_DEROGATION",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/simulation")
  SimulationDeliberation simuler(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Valid @RequestBody SimulationRequete requete) {
    return service.simuler(deliberationId, requete.seuils().stream()
        .map(s -> new SimulationDeliberation.Seuil(s.conditionId(), s.valeur(), s.seuilLimite()))
        .toList());
  }

  @Schema(description = "Seuils à simuler")
  record SimulationRequete(
      @Schema(description = "Au moins un seuil")
          @NotEmpty(message = "Indiquez au moins un seuil à simuler.")
          List<@Valid @NotNull(message = "Un seuil est vide.") SeuilRequete> seuils) {}

  @Schema(description = "Seuil simulé d'une condition")
  record SeuilRequete(
      @Schema(description = "Condition d'une règle figée", example = "31")
          @NotNull(message = "La condition est obligatoire.") Long conditionId,
      @Schema(description = "Valeur simulée", example = "42")
          @NotNull(message = "La valeur est obligatoire.") BigDecimal valeur,
      @Schema(description = "Seuil limite simulé ; absent : pas de marge", example = "40")
          BigDecimal seuilLimite) {}
}
