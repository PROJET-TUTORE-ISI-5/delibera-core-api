package com.delibera.importation.web;

import static com.delibera.importation.web.DocumentationImport.PROBLEME;
import static com.delibera.importation.web.DocumentationImport.TAG;
import static com.delibera.importation.web.DocumentationImport.TAG_DESCRIPTION;

import com.delibera.importation.service.EtudiantService;
import com.delibera.importation.service.VuesEtudiants.EtudiantVue;
import com.delibera.importation.service.VuesEtudiants.FicheEtudiant;
import com.delibera.importation.service.VuesEtudiants.InscriptionVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consultation des étudiants et des inscriptions annuelles importés. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class EtudiantController {

  private final EtudiantService service;

  EtudiantController(EtudiantService service) {
    this.service = service;
  }

  @Operation(
      summary = "Rechercher les étudiants",
      description = "Étudiants de l'école, filtrés sur le matricule, le nom ou le prénom (sans "
          + "casse), par ordre alphabétique. Permission : DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Page d'étudiants")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DOSSIER_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/etudiants")
  Page<EtudiantVue> rechercher(
      @Parameter(description = "Texte cherché dans le matricule, le nom ou le prénom",
          example = "ETU-00") @RequestParam(required = false) String q,
      @ParameterObject @PageableDefault(sort = {"nom", "prenom"}) Pageable page) {
    return service.rechercher(q, page);
  }

  @Operation(
      summary = "Lire la fiche d'un étudiant",
      description = "L'étudiant et ses inscriptions annuelles, les plus récentes d'abord. "
          + "Permission : DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Fiche de l'étudiant",
      content = @Content(schema = @Schema(implementation = FicheEtudiant.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DOSSIER_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : étudiant inconnu "
          + "dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/etudiants/{etudiantId}")
  FicheEtudiant lire(
      @Parameter(description = "Identifiant de l'étudiant", example = "301")
          @PathVariable Long etudiantId) {
    return service.lire(etudiantId);
  }

  @Operation(
      summary = "Lister les inscriptions annuelles d'un niveau",
      description = "Population d'une année et d'un niveau (celle de leur délibération), par "
          + "ordre alphabétique. Permission : DOSSIER_CONSULTER sur le niveau (A8).")
  @ApiResponse(responseCode = "200", description = "Page d'inscriptions")
  @ApiResponse(responseCode = "400", description = "Année ou niveau absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DOSSIER_CONSULTER absente, ou "
          + "niveau hors du périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : année ou niveau "
          + "inconnus dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/inscriptions-annuelles")
  Page<InscriptionVue> inscriptions(
      @Parameter(description = "Année académique", example = "51") @RequestParam Long anneeId,
      @Parameter(description = "Niveau", example = "11") @RequestParam Long niveauId,
      @ParameterObject @PageableDefault(sort = {"etudiant.nom", "etudiant.prenom"})
          Pageable page) {
    return service.inscriptions(anneeId, niveauId, page);
  }
}
