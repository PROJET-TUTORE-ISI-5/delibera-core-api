package com.delibera.audit.web;

import static com.delibera.audit.web.DocumentationAudit.PROBLEME;
import static com.delibera.audit.web.DocumentationAudit.TAG;
import static com.delibera.audit.web.DocumentationAudit.TAG_DESCRIPTION;
import static com.delibera.audit.web.DocumentationAudit.XLSX;

import com.delibera.audit.service.ConsultationJournal;
import com.delibera.audit.service.VuesAudit.ActionVue;
import com.delibera.audit.service.VuesAudit.DetailEntreeAudit;
import com.delibera.audit.service.VuesAudit.EntreeAudit;
import com.delibera.audit.service.VuesAudit.FichierExport;
import com.delibera.audit.service.VuesAudit.FiltreAudit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Journal d'audit (CU11) : recherche, détail, catalogue des actions, export. Lecture seule ;
 * aucune route d'écriture. Permission : {@code AUDIT_CONSULTER}.
 */
@RestController
@RequestMapping("/api/v1/journal-audit")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class JournalAuditController {

  private final ConsultationJournal service;

  JournalAuditController(ConsultationJournal service) {
    this.service = service;
  }

  @Operation(
      summary = "Rechercher dans le journal",
      description = "CU11. Entrées de l'école, 50 par page, de la plus récente à la plus "
          + "ancienne. Texte cherché dans l'objet et le motif sans tenir compte de la casse ni "
          + "des accents. Permission : AUDIT_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Page d'entrées")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission AUDIT_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "PERIODE_INVALIDE : « du » suit « au »",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<EntreeAudit> rechercher(@ParameterObject FiltreAudit filtre,
      @Parameter(description = "Numéro de page, à partir de 0", example = "0")
          @RequestParam(defaultValue = "0") int page) {
    return service.rechercher(filtre, page);
  }

  @Operation(
      summary = "Lister les actions du journal",
      description = "CU11. Code, libellé et catégorie de chaque action, pour le filtre "
          + "« Action » et la couleur des badges. Permission : AUDIT_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Actions connues",
      content = @Content(array = @ArraySchema(schema = @Schema(implementation = ActionVue.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission AUDIT_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/actions")
  List<ActionVue> actions() {
    return service.actions();
  }

  @Operation(
      summary = "Exporter le journal",
      description = "CU11. Classeur XLSX des entrées filtrées (mêmes filtres que la recherche), "
          + "dates dans le fuseau de l'école. L'export est journalisé (JOURNAL_EXPORTE). "
          + "Permission : AUDIT_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Classeur XLSX",
      content = @Content(mediaType = XLSX,
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission AUDIT_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "PERIODE_INVALIDE : « du » suit « au »",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/export")
  ResponseEntity<byte[]> exporter(@ParameterObject FiltreAudit filtre) {
    FichierExport fichier = service.exporter(filtre);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(XLSX))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }

  @Operation(
      summary = "Lire une entrée du journal",
      description = "CU11. Auteur, adresse IP, action, objet, valeurs avant et après, motif, et "
          + "historique de l'objet visé. Permission : AUDIT_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Entrée trouvée",
      content = @Content(schema = @Schema(implementation = DetailEntreeAudit.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission AUDIT_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : entrée inconnue "
          + "dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{entreeId}")
  DetailEntreeAudit lire(
      @Parameter(description = "Identifiant de l'entrée", example = "88001")
          @PathVariable Long entreeId) {
    return service.lire(entreeId);
  }
}
