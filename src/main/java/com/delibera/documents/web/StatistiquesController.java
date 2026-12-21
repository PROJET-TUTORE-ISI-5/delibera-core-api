package com.delibera.documents.web;

import static com.delibera.documents.web.ProcesVerbalController.PROBLEME;
import static com.delibera.documents.web.ProcesVerbalController.XLSX;

import com.delibera.documents.service.DocumentService;
import com.delibera.documents.service.FichierDocument;
import com.delibera.documents.service.Statistiques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Statistiques des délibérations (CU10, décision 0028). */
@RestController
@RequestMapping("/api/v1/statistiques")
@Tag(name = ProcesVerbalController.TAG, description = ProcesVerbalController.TAG_DESCRIPTION)
class StatistiquesController {

  private final DocumentService service;

  StatistiquesController(DocumentService service) {
    this.service = service;
  }

  @Operation(
      summary = "Statistiques",
      description = "CU10. Sur les délibérations pré-délibérées où l'utilisateur a "
          + "STATS_CONSULTER (rôle sur le niveau, ou président du jury) : effectifs, délibérés, "
          + "admis, taux d'admission ((admis + admis après rattrapage) / délibérés) et "
          + "répartition des résultats retenus, au total, par délibération et par filière. "
          + "Provisoires si une délibération n'est pas clôturée. Aucune donnée nominative.")
  @ApiResponse(responseCode = "200", description = "Statistiques",
      content = @Content(schema = @Schema(implementation = Statistiques.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Aucune délibération du filtre accessible "
          + "avec STATS_CONSULTER",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Statistiques statistiques(
      @Parameter(description = "Année académique", example = "3")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Niveau", example = "5")
          @RequestParam(required = false) Long niveauId,
      @Parameter(description = "Filière", example = "2")
          @RequestParam(required = false) Long filiereId) {
    return service.statistiques(anneeId, niveauId, filiereId);
  }

  @Operation(
      summary = "Exporter les statistiques",
      description = "CU10. Classeur XLSX : « Synthèse », « Par niveau », « Par filière » (taux "
          + "par formule), et « Décisions du jury » (matricule, décision, motif) sur les "
          + "délibérations où l'utilisateur a aussi DOSSIER_CONSULTER, absente sinon. "
          + "Permission : STATS_CONSULTER. Journal : STATISTIQUES_EXPORTEES.")
  @ApiResponse(responseCode = "200", description = "Classeur XLSX",
      content = @Content(mediaType = XLSX,
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Aucune délibération du filtre accessible "
          + "avec STATS_CONSULTER",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/export")
  ResponseEntity<byte[]> exporter(
      @Parameter(description = "Année académique", example = "3")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Niveau", example = "5")
          @RequestParam(required = false) Long niveauId,
      @Parameter(description = "Filière", example = "2")
          @RequestParam(required = false) Long filiereId) {
    FichierDocument fichier = service.exporterStatistiques(anneeId, niveauId, filiereId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(fichier.typeMime()))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }
}
