package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;

import com.delibera.deliberation.service.RattrapageService;
import com.delibera.deliberation.service.RattrapageService.Saisie;
import com.delibera.deliberation.service.RattrapageVue;
import com.delibera.importation.domaine.StatutNote;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Résultats de rattrapage d'une délibération (CU07, décision 0032). */
@RestController
@RequestMapping("/api/v1/deliberations/{deliberationId}/rattrapage")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class RattrapageController {

  private final RattrapageService service;

  RattrapageController(RattrapageService service) {
    this.service = service;
  }

  @Operation(
      summary = "Résultats de rattrapage",
      description = "Une ligne par étudiant et par EC : notes attendues (EC non acquis en "
          + "session normale, prévu au rattrapage, d'après les paramètres figés ; aucune avant "
          + "la pré-délibération) et notes de rattrapage actives. Une note sur un EC acquis en "
          + "session normale est SIGNALEE jusqu'à sa confirmation ou son exclusion. Permission : "
          + "RATTRAPAGE_SAISIR ou DOSSIER_CONSULTER (jury compris).")
  @ApiResponse(responseCode = "200", description = "Résultats de rattrapage",
      content = @Content(schema = @Schema(implementation = RattrapageVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni RATTRAPAGE_SAISIR ni DOSSIER_CONSULTER",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  RattrapageVue lire(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.lire(deliberationId);
  }

  @Operation(
      summary = "Enregistrer des notes de rattrapage",
      description = "Toutes ou aucune. L'évaluation de rattrapage de l'EC est reprise, ou créée "
          + "avec le libellé du type. Une note identique est sans effet ; une autre remplace la "
          + "note active (NOTE_REMPLACEE). Avant l'ouverture de la séance. Permission : "
          + "RATTRAPAGE_SAISIR. Journal : NOTE_SAISIE, NOTE_REMPLACEE.")
  @ApiResponse(responseCode = "200", description = "Résultats de rattrapage mis à jour",
      content = @Content(schema = @Schema(implementation = RattrapageVue.class)))
  @ApiResponse(responseCode = "400", description = "Corps invalide",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Sans RATTRAPAGE_SAISIR sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE (inscription hors de "
          + "la délibération)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RATTRAPAGE_CLOS, NOTE_INVALIDE, "
          + "RATTRAPAGE_NON_PREVU, SESSION_ABSENTE ou ANNEE_NON_OUVERTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/notes")
  RattrapageVue saisir(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Valid @RequestBody SaisiesRequete requete) {
    return service.saisir(deliberationId, requete.notes().stream()
        .map(n -> new Saisie(n.inscriptionPedagogiqueId(), n.valeur(), n.statut()))
        .toList());
  }

  @Operation(
      summary = "Confirmer une note signalée",
      description = "Garde la note de rattrapage d'un EC acquis en session normale : elle "
          + "remplace la session normale au calcul. Avant l'ouverture de la séance. Permission : "
          + "RATTRAPAGE_SAISIR. Journal : NOTE_RAT_CONFIRMEE.")
  @ApiResponse(responseCode = "200", description = "Résultats de rattrapage mis à jour",
      content = @Content(schema = @Schema(implementation = RattrapageVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Sans RATTRAPAGE_SAISIR sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RATTRAPAGE_CLOS ou NOTE_NON_SIGNALEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/notes/{noteId}/confirmation")
  RattrapageVue confirmer(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Parameter(description = "Identifiant de la note", example = "501")
          @PathVariable Long noteId) {
    return service.confirmer(deliberationId, noteId);
  }

  @Operation(
      summary = "Exclure une note signalée",
      description = "Désactive la note de rattrapage d'un EC acquis en session normale, sans "
          + "remplaçante : le calcul reprend la session normale. Avant l'ouverture de la séance. "
          + "Permission : RATTRAPAGE_SAISIR. Journal : NOTE_RAT_EXCLUE.")
  @ApiResponse(responseCode = "200", description = "Résultats de rattrapage mis à jour",
      content = @Content(schema = @Schema(implementation = RattrapageVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Sans RATTRAPAGE_SAISIR sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RATTRAPAGE_CLOS ou NOTE_NON_SIGNALEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/notes/{noteId}/exclusion")
  RattrapageVue exclure(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Parameter(description = "Identifiant de la note", example = "501")
          @PathVariable Long noteId) {
    return service.exclure(deliberationId, noteId);
  }

  @Schema(description = "Notes de rattrapage à enregistrer")
  record SaisiesRequete(
      @Schema(description = "Notes, 500 au plus")
          @NotNull(message = "La liste des notes est obligatoire.")
          @Size(max = 500, message = "500 notes au plus par envoi.")
          List<@Valid NoteRequete> notes) {}

  @Schema(description = "Note de rattrapage")
  record NoteRequete(
      @Schema(description = "Inscription pédagogique", example = "301")
          @NotNull(message = "L'inscription pédagogique est obligatoire.")
          Long inscriptionPedagogiqueId,
      @Schema(description = "Valeur sur 20 ; absente si le statut n'est pas PRESENT",
          example = "11.50") BigDecimal valeur,
      @Schema(description = "Statut de la note", example = "PRESENT")
          @NotNull(message = "Le statut est obligatoire.") StatutNote statut) {}
}
