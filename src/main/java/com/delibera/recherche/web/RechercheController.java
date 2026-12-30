package com.delibera.recherche.web;

import com.delibera.recherche.service.RechercheService;
import com.delibera.recherche.service.RechercheService.Resultats;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Recherche globale du client web (Ctrl+K, décision 0050). */
@RestController
@Tag(name = RechercheController.TAG, description = "Recherche globale dans l'école active "
    + "(décision 0050) : étudiants, délibérations, comptes et réclamations, selon les "
    + "permissions.")
class RechercheController {

  static final String TAG = "Recherche globale";
  static final int LONGUEUR_MAX = 100;
  private static final String PROBLEME = "application/problem+json";

  private final RechercheService recherche;

  RechercheController(RechercheService recherche) {
    this.recherche = recherche;
  }

  @Operation(summary = "Rechercher dans l'école",
      description = "Au plus 5 résultats par rubrique, dans l'école active. Chaque rubrique "
          + "suit la liste dont elle vient : étudiants (DOSSIER_CONSULTER, avec leur dossier "
          + "le plus récent parmi les délibérations visibles), délibérations (périmètre et "
          + "jurys), comptes (UTILISATEUR_GERER), réclamations (RECLAMATION_TRAITER ou "
          + "REOUVERTURE_AUTORISER sur la délibération). Une rubrique sans permission est vide. "
          + "Moins de 2 caractères : résultats vides. Rien n'est journalisé.")
  @ApiResponse(responseCode = "200", description = "Résultats par rubrique",
      content = @Content(schema = @Schema(implementation = Resultats.class)))
  @ApiResponse(responseCode = "400", description = "Texte de plus de 100 caractères",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte de la plateforme, "
      + "sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/recherche")
  Resultats rechercher(
      @Parameter(description = "Texte cherché : matricule, nom, année, niveau, e-mail, numéro "
          + "de réclamation", example = "ETU-00")
          @RequestParam(defaultValue = "") String q) {
    if (q.length() > LONGUEUR_MAX) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "La recherche compte " + LONGUEUR_MAX + " caractères au plus.");
    }
    return recherche.rechercher(q);
  }
}
