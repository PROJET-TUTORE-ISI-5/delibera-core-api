package com.delibera.portail.web;

import static com.delibera.portail.web.DocumentationPortail.PROBLEME;

import com.delibera.documents.service.FichierDocument;
import com.delibera.portail.service.AccesEtudiantService;
import com.delibera.portail.service.AccesEtudiantVue;
import com.delibera.portail.service.CodeAccesEmis;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Codes d'activation du portail, pour le gestionnaire (décision 0048). */
@RestController
@Tag(name = DocumentationPortail.TAG, description = DocumentationPortail.TAG_DESCRIPTION)
class AccesEtudiantController {

  private final AccesEtudiantService service;

  AccesEtudiantController(AccesEtudiantService service) {
    this.service = service;
  }

  /** @param tous facultatif, faux par défaut */
  record EmissionRequete(@NotNull Long anneeId, @NotNull Long niveauId, Boolean tous) {}

  @Operation(summary = "Accès des étudiants d'un niveau au portail",
      description = "Étudiants inscrits dans le niveau cette année, par nom : sans accès, code "
          + "en attente, code expiré ou accès actif. Permission : ETUDIANT_ACCES_GERER sur le "
          + "niveau.")
  @ApiResponse(responseCode = "200", description = "Accès des étudiants",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = AccesEtudiantVue.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission ETUDIANT_ACCES_GERER absente "
          + "sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : aucun inscrit",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/acces-etudiants")
  List<AccesEtudiantVue> lister(
      @Parameter(description = "Année académique", example = "1") @RequestParam Long anneeId,
      @Parameter(description = "Niveau", example = "2") @RequestParam Long niveauId) {
    return service.lister(anneeId, niveauId);
  }

  @Operation(summary = "Émettre les codes d'activation d'un niveau (feuille PDF)",
      description = "Un code par étudiant, valable 30 jours, rendu une seule fois dans la "
          + "feuille à distribuer. Sans « tous », seuls les étudiants sans accès ou au code "
          + "expiré reçoivent un code. Journal : CODES_ACCES_ETUDIANTS_EMIS.")
  @ApiResponse(responseCode = "200", description = "Feuille des codes",
      content = @Content(mediaType = "application/pdf",
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "400", description = "Année ou niveau manquant",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission ETUDIANT_ACCES_GERER absente "
          + "sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : aucun inscrit",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "AUCUN_CODE_A_EMETTRE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/acces-etudiants/codes")
  ResponseEntity<byte[]> emettreCodes(@Valid @RequestBody EmissionRequete r) {
    FichierDocument fichier = service.emettreCodes(r.anneeId(), r.niveauId(),
        Boolean.TRUE.equals(r.tous()));
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(fichier.typeMime()))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }

  @Operation(summary = "Émettre un code d'activation pour un étudiant",
      description = "Première remise ou mot de passe oublié : le code remplace le précédent "
          + "et, une fois employé, le mot de passe. Permission : ETUDIANT_ACCES_GERER sur un "
          + "niveau où l'étudiant a été inscrit. Journal : CODE_ACCES_ETUDIANT_EMIS.")
  @ApiResponse(responseCode = "200", description = "Code émis, donné une seule fois",
      content = @Content(schema = @Schema(implementation = CodeAccesEmis.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission ETUDIANT_ACCES_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : étudiant inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/etudiants/{etudiantId}/code-acces")
  CodeAccesEmis emettreCode(
      @Parameter(description = "Étudiant", example = "12") @PathVariable Long etudiantId) {
    return service.emettreCode(etudiantId);
  }
}
