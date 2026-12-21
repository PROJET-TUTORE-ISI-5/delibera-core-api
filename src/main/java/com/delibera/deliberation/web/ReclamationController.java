package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;

import com.delibera.deliberation.domaine.StatutReclamation;
import com.delibera.deliberation.service.ReclamationService;
import com.delibera.deliberation.service.ReclamationVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Réclamations et réouverture d'une délibération publiée (CU14). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class ReclamationController {

  private final ReclamationService service;

  ReclamationController(ReclamationService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les réclamations",
      description = "Réclamations d'une délibération, les plus récentes d'abord, avec la "
          + "demande de réouverture et son autorisation. Permission : "
          + "RECLAMATION_TRAITER, ou REOUVERTURE_AUTORISER (président du jury).")
  @ApiResponse(responseCode = "200", description = "Réclamations",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = ReclamationVue.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni RECLAMATION_TRAITER ni "
          + "REOUVERTURE_AUTORISER",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/deliberations/{deliberationId}/reclamations")
  List<ReclamationVue> lister(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.lister(deliberationId);
  }

  @Operation(
      summary = "Enregistrer une réclamation",
      description = "Le gestionnaire saisit la réclamation d'un étudiant de la délibération, "
          + "sur un EC de la version en vigueur ou sur la décision. La délibération "
          + "doit être publiée. Déposée après la publication + delaiReclamationJours,"
          + " elle est close aussitôt HORS_DELAI. Permission : RECLAMATION_TRAITER. "
          + "Journal : RECLAMATION_ENREGISTREE.")
  @ApiResponse(responseCode = "201", description = "Réclamation enregistrée (RECUE ou HORS_DELAI)",
      content = @Content(schema = @Schema(implementation = ReclamationVue.class)))
  @ApiResponse(responseCode = "400", description = "Champs obligatoires absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission RECLAMATION_TRAITER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RECLAMATION_INVALIDE : délibération non "
          + "publiée, étudiant sans situation, EC hors de sa situation, objet ou motif vide",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/deliberations/{deliberationId}/reclamations")
  @ResponseStatus(HttpStatus.CREATED)
  ReclamationVue enregistrer(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Valid @RequestBody ReclamationRequete requete) {
    return service.enregistrer(deliberationId, requete.inscriptionAnnuelleId(),
        requete.resultatEcId(), requete.objet(), requete.motif());
  }

  @Operation(
      summary = "Demander la réouverture",
      description = "Le gestionnaire demande la réouverture de la délibération clôturée sur une "
          + "réclamation reçue, qui passe EN_INSTRUCTION ; le président l'autorise ensuite. "
          + "Permission : RECLAMATION_TRAITER. Journal : REOUVERTURE_DEMANDEE.")
  @ApiResponse(responseCode = "200", description = "Réclamation en instruction",
      content = @Content(schema = @Schema(implementation = ReclamationVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission RECLAMATION_TRAITER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE, RECLAMATION_INVALIDE "
          + "(réclamation non reçue) ou TRANSITION_INTERDITE (délibération non clôturée)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/reclamations/{reclamationId}/demande-reouverture")
  ReclamationVue demanderReouverture(
      @Parameter(description = "Identifiant de la réclamation", example = "7")
          @PathVariable Long reclamationId,
      @RequestBody MotifRequete requete) {
    return service.demanderReouverture(reclamationId, requete.motif());
  }

  @Operation(
      summary = "Autoriser la réouverture",
      description = "Le président autorise la réouverture demandée sur une réclamation : la "
          + "délibération passe ROUVERTE ; le jury statue, relève ou recalcule, puis "
          + "le président valide de nouveau. Permission : REOUVERTURE_AUTORISER "
          + "(président du jury). Journal : REOUVERTURE.")
  @ApiResponse(responseCode = "200", description = "Réouverture autorisée",
      content = @Content(schema = @Schema(implementation = ReclamationVue.class)))
  @ApiResponse(responseCode = "400", description = "Champs obligatoires absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni REOUVERTURE_AUTORISER ni président du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE, RECLAMATION_INVALIDE "
          + "(aucune demande en attente, autre délibération) ou TRANSITION_INTERDITE "
          + "(délibération non clôturée ou non publiée)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/deliberations/{deliberationId}/reouverture")
  ReclamationVue rouvrir(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Valid @RequestBody ReouvertureRequete requete) {
    return service.rouvrir(deliberationId, requete.reclamationId(), requete.motif());
  }

  @Operation(
      summary = "Clore une réclamation",
      description = "ACCEPTEE après la correction : la délibération a été rouverte depuis le "
          + "dépôt puis clôturée de nouveau ; REJETEE si elle n'est pas fondée. Issue"
          + " obligatoire. Permission : RECLAMATION_TRAITER. Journal : "
          + "RECLAMATION_CLOTUREE.")
  @ApiResponse(responseCode = "200", description = "Réclamation close",
      content = @Content(schema = @Schema(implementation = ReclamationVue.class)))
  @ApiResponse(responseCode = "400", description = "Champs obligatoires absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission RECLAMATION_TRAITER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE (issue vide) ou "
          + "RECLAMATION_INVALIDE (déjà close, statut non permis, acceptée sans correction)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/reclamations/{reclamationId}/cloture")
  ReclamationVue cloturer(
      @Parameter(description = "Identifiant de la réclamation", example = "7")
          @PathVariable Long reclamationId,
      @Valid @RequestBody ClotureRequete requete) {
    return service.cloturer(reclamationId, requete.statut(), requete.issue());
  }

  @Schema(description = "Réclamation d'un étudiant")
  record ReclamationRequete(
      @Schema(description = "Inscription annuelle de l'étudiant", example = "41")
          @NotNull(message = "L'inscription de l'étudiant est obligatoire.")
          Long inscriptionAnnuelleId,
      @Schema(description = "Résultat d'EC contesté ; absent pour la décision", example = "305")
          Long resultatEcId,
      @Schema(description = "Objet", example = "Note d'examen mal reportée") String objet,
      @Schema(description = "Motif", example = "La copie porte 12, le relevé 5") String motif) {}

  @Schema(description = "Motif d'une demande")
  record MotifRequete(
      @Schema(description = "Motif", example = "Erreur de report confirmée") String motif) {}

  @Schema(description = "Autorisation de réouverture")
  record ReouvertureRequete(
      @Schema(description = "Réclamation en instruction", example = "7")
          @NotNull(message = "La réclamation est obligatoire.") Long reclamationId,
      @Schema(description = "Motif", example = "Erreur de report confirmée") String motif) {}

  @Schema(description = "Clôture d'une réclamation")
  record ClotureRequete(
      @Schema(description = "ACCEPTEE ou REJETEE", example = "ACCEPTEE")
          @NotNull(message = "Le statut est obligatoire.") StatutReclamation statut,
      @Schema(description = "Issue", example = "Note corrigée, nouvelle décision ADMIS")
          String issue) {}
}
