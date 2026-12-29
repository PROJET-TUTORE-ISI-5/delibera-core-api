package com.delibera.portail.web;

import static com.delibera.portail.web.DocumentationPortail.PROBLEME;

import com.delibera.documents.service.FichierDocument;
import com.delibera.portail.service.EspaceEtudiantService;
import com.delibera.portail.service.EspaceEtudiantService.Moi;
import com.delibera.portail.service.VuesPortail.AnneeEtudiant;
import com.delibera.portail.service.VuesPortail.DetteEtudiant;
import com.delibera.portail.service.VuesPortail.ReclamationEtudiant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Espace de l'étudiant connecté (décision 0048) : jeton étudiant seulement. */
@RestController
@Tag(name = DocumentationPortail.TAG, description = DocumentationPortail.TAG_DESCRIPTION)
@ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
    content = @Content(mediaType = PROBLEME,
        schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(responseCode = "403", description = "Jeton du personnel : réservé aux étudiants",
    content = @Content(mediaType = PROBLEME,
        schema = @Schema(implementation = ProblemDetail.class)))
class EspaceEtudiantController {

  private final EspaceEtudiantService service;

  EspaceEtudiantController(EspaceEtudiantService service) {
    this.service = service;
  }

  record DepotRequete(@NotNull Long situationId, Long resultatEcId,
      @NotBlank @Size(max = 200) String objet, @NotBlank @Size(max = 2000) String motif) {}

  @Operation(summary = "Étudiant connecté : identité et école")
  @ApiResponse(responseCode = "200", description = "Étudiant connecté",
      content = @Content(schema = @Schema(implementation = Moi.class)))
  @GetMapping("/api/v1/etudiant/moi")
  Moi moi() {
    return service.moi();
  }

  @Operation(summary = "Étudiant : ses années et leurs résultats publiés",
      description = "Les plus récentes d'abord. Le résultat (décision du jury, sinon "
          + "proposition), les crédits, la moyenne et les notes d'EC n'apparaissent qu'après la "
          + "publication ; pendant une réouverture, l'année est « en révision ».")
  @ApiResponse(responseCode = "200", description = "Parcours",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = AnneeEtudiant.class))))
  @GetMapping("/api/v1/etudiant/parcours")
  List<AnneeEtudiant> parcours() {
    return service.parcours();
  }

  @Operation(summary = "Étudiant : relevé PDF d'un résultat publié")
  @ApiResponse(responseCode = "200", description = "Relevé de notes",
      content = @Content(mediaType = "application/pdf",
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : situation d'un "
          + "autre étudiant ou résultat non publié",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/etudiant/situations/{situationId}/releve")
  ResponseEntity<byte[]> releve(
      @Parameter(description = "Situation d'un résultat publié", example = "40")
      @PathVariable Long situationId) {
    FichierDocument fichier = service.releve(situationId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(fichier.typeMime()))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }

  @Operation(summary = "Étudiant : EC à reprendre",
      description = "Dettes du dernier résultat publié ; vide sans résultat publié.")
  @ApiResponse(responseCode = "200", description = "Dettes",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = DetteEtudiant.class))))
  @GetMapping("/api/v1/etudiant/dettes")
  List<DetteEtudiant> dettes() {
    return service.dettes();
  }

  @Operation(summary = "Étudiant : ses réclamations et leur suivi")
  @ApiResponse(responseCode = "200", description = "Réclamations, les plus récentes d'abord",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = ReclamationEtudiant.class))))
  @GetMapping("/api/v1/etudiant/reclamations")
  List<ReclamationEtudiant> reclamations() {
    return service.reclamations();
  }

  @Operation(summary = "Étudiant : déposer une réclamation",
      description = "Sur un résultat publié, pendant le délai qui suit la publication : sur un "
          + "EC (resultatEcId) ou sur la décision. Même circuit qu'au guichet ; le président "
          + "du jury et les gestionnaires du niveau sont prévenus. Journal : "
          + "RECLAMATION_ENREGISTREE.")
  @ApiResponse(responseCode = "201", description = "Réclamation reçue",
      content = @Content(schema = @Schema(implementation = ReclamationEtudiant.class)))
  @ApiResponse(responseCode = "400", description = "Champ manquant ou trop long",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : situation d'un "
          + "autre étudiant ou résultat non publié",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RECLAMATION_HORS_DELAI ; "
          + "RECLAMATION_INVALIDE (EC d'une autre situation, résultats en révision)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/etudiant/reclamations")
  @ResponseStatus(HttpStatus.CREATED)
  ReclamationEtudiant deposer(@Valid @RequestBody DepotRequete r) {
    return service.deposer(r.situationId(), r.resultatEcId(), r.objet(), r.motif());
  }
}
