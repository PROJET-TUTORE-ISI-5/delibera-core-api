package com.delibera.importation.web;

import static com.delibera.importation.web.DocumentationImport.PROBLEME;
import static com.delibera.importation.web.DocumentationImport.TAG;
import static com.delibera.importation.web.DocumentationImport.TAG_DESCRIPTION;

import com.delibera.importation.domaine.StatutNote;
import com.delibera.importation.service.SaisieNoteService;
import com.delibera.importation.service.SaisieNoteService.NoteSaisie;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Saisie manuelle d'une note (décision 0009). */
@RestController
@RequestMapping("/api/v1/notes")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class NoteController {

  private final SaisieNoteService service;

  NoteController(SaisieNoteService service) {
    this.service = service;
  }

  @Operation(
      summary = "Saisir ou corriger une note",
      description = "Crée une note d'origine SAISIE pour une inscription pédagogique et une "
          + "évaluation. Une note active de la même évaluation n'est jamais modifiée : elle "
          + "devient inactive et la nouvelle la désigne (BNF04, journal NOTE_REMPLACEE). Une "
          + "note identique à la note active n'en crée pas de nouvelle (200). Permission : "
          + "NOTE_SAISIR, ou RATTRAPAGE_SAISIR pour une évaluation de rattrapage, sur le niveau "
          + "de l'étudiant (A8).")
  @ApiResponse(responseCode = "201", description = "Note créée",
      content = @Content(schema = @Schema(implementation = NoteSaisie.class)))
  @ApiResponse(responseCode = "200", description = "Note identique à la note active, inchangée",
      content = @Content(schema = @Schema(implementation = NoteSaisie.class)))
  @ApiResponse(responseCode = "400", description = "Inscription, évaluation ou statut absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : inscription "
          + "pédagogique ou évaluation inconnues dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ANNEE_NON_OUVERTE, NOTE_INCOHERENTE "
          + "(évaluation d'un autre enseignement) ou NOTE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<NoteSaisie> saisir(@Valid @RequestBody SaisieRequete requete) {
    NoteSaisie note = service.saisir(requete.inscriptionPedagogiqueId(), requete.evaluationId(),
        requete.valeur(), requete.statut());
    return ResponseEntity.status(note.creee() ? HttpStatus.CREATED : HttpStatus.OK).body(note);
  }

  @Schema(description = "Note à saisir")
  record SaisieRequete(
      @Schema(description = "Inscription pédagogique de l'étudiant", example = "301")
          @NotNull(message = "L'inscription pédagogique est obligatoire.")
          Long inscriptionPedagogiqueId,
      @Schema(description = "Évaluation", example = "41")
          @NotNull(message = "L'évaluation est obligatoire.") Long evaluationId,
      @Schema(description = "Valeur sur 20, deux décimales au plus ; vide si le statut n'est "
          + "pas PRESENT", example = "14.50") BigDecimal valeur,
      @Schema(description = "Statut de la note")
          @NotNull(message = "Le statut est obligatoire.") StatutNote statut) {}
}
