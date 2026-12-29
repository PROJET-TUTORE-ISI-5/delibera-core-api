package com.delibera.portail.web;

import static com.delibera.portail.web.DocumentationPortail.PROBLEME;

import com.delibera.portail.service.EspaceEtudiantService;
import com.delibera.portail.service.EspaceEtudiantService.Moi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Espace de l'étudiant connecté (décision 0048) : jeton étudiant seulement. */
@RestController
@Tag(name = DocumentationPortail.TAG, description = DocumentationPortail.TAG_DESCRIPTION)
class EspaceEtudiantController {

  private final EspaceEtudiantService service;

  EspaceEtudiantController(EspaceEtudiantService service) {
    this.service = service;
  }

  @Operation(summary = "Étudiant connecté : identité et école")
  @ApiResponse(responseCode = "200", description = "Étudiant connecté",
      content = @Content(schema = @Schema(implementation = Moi.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Jeton du personnel : réservé aux étudiants",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/etudiant/moi")
  Moi moi() {
    return service.moi();
  }
}
