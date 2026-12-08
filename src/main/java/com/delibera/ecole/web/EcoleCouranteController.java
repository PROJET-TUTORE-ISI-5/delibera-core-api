package com.delibera.ecole.web;

import static com.delibera.ecole.web.DocumentationEcole.PROBLEME;
import static com.delibera.ecole.web.DocumentationEcole.TAG;
import static com.delibera.ecole.web.DocumentationEcole.TAG_DESCRIPTION;

import com.delibera.ecole.service.EcoleCouranteService;
import com.delibera.ecole.service.EcoleCouranteService.EcoleCourante;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** École de l'utilisateur connecté : en-tête du client et « Paramétrer son école ». */
@RestController
@RequestMapping("/api/v1/ecoles/courante")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class EcoleCouranteController {

  private final EcoleCouranteService ecole;

  EcoleCouranteController(EcoleCouranteService ecole) {
    this.ecole = ecole;
  }

  @Schema(description = "École du jeton, pour l'en-tête du client et l'onglet « École »")
  record EcoleCouranteReponse(
      @Schema(description = "Code (non modifiable par l'école)", example = "SJI") String code,
      @Schema(description = "Nom", example = "Institut Saint-Jean Ingénieur") String nom,
      @Schema(description = "Sigle", example = "SJI") String sigle,
      @Schema(description = "Fuseau horaire IANA", example = "Africa/Douala")
          String fuseauHoraire,
      @Schema(description = "Code TOTP exigé à la connexion", example = "true")
          boolean doubleAuthentification,
      @Schema(description = "Un logo est déposé ; toujours faux tant que le dépôt du logo "
          + "(M8) n'existe pas", example = "false") boolean logo,
      @Schema(description = "Comptes non désactivés de l'école, pour confirmer l'activation "
          + "de la double authentification ; présent seulement avec PARAM_GERER",
          nullable = true, example = "42") Long nombreComptesActifs) {

    static EcoleCouranteReponse de(EcoleCourante e) {
      return new EcoleCouranteReponse(e.code(), e.nom(), e.sigle(), e.fuseauHoraire(),
          e.doubleAuthentification(), e.logo(), e.nombreComptesActifs());
    }
  }

  @Schema(description = "Réglages de l'école ; un champ absent ne change pas")
  record ParametrerEcoleRequete(
      @Schema(description = "Nom", nullable = true, example = "Institut Saint-Jean")
          @Size(min = 1, max = 150, message = "Le nom compte de 1 à 150 caractères.")
          String nom,
      @Schema(description = "Sigle, de 2 à 12 caractères", nullable = true, example = "ISJ")
          @Size(min = 2, max = 12, message = "Le sigle compte de 2 à 12 caractères.")
          String sigle,
      @Schema(description = "Fuseau horaire IANA", nullable = true, example = "Africa/Douala")
          @Size(min = 1, max = 64, message = "Le fuseau compte de 1 à 64 caractères.")
          String fuseauHoraire,
      @Schema(description = "Exiger le code TOTP à la connexion", nullable = true,
          example = "true") Boolean doubleAuthentification) {}

  @Operation(summary = "Lire son école",
      description = "Tout utilisateur d'une école. Code, nom, sigle, fuseau, double "
          + "authentification et présence d'un logo ; avec PARAM_GERER, aussi le nombre de "
          + "comptes actifs. Un compte de la plateforme (sans école) reçoit 403.")
  @ApiResponse(responseCode = "200", description = "École du jeton",
      content = @Content(schema = @Schema(implementation = EcoleCouranteReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  EcoleCouranteReponse lire() {
    return EcoleCouranteReponse.de(ecole.lire());
  }

  @Operation(summary = "Paramétrer son école",
      description = "Permission : PARAM_GERER. Nom, sigle, fuseau horaire ou double "
          + "authentification de l'école du jeton ; un champ absent ne change pas. Activer la "
          + "double authentification ne ferme pas les sessions : le code est demandé à la "
          + "connexion suivante, et un compte sans application passe d'abord par "
          + "l'enrôlement. Chaque changement est journalisé (ECOLE_MODIFIEE, avant et après).")
  @ApiResponse(responseCode = "200", description = "École modifiée",
      content = @Content(schema = @Schema(implementation = EcoleCouranteReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission PARAM_GERER "
      + "absente", content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "NOM_OBLIGATOIRE, SIGLE_INVALIDE, FUSEAU_HORAIRE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PatchMapping
  EcoleCouranteReponse parametrer(@Valid @RequestBody ParametrerEcoleRequete requete) {
    return EcoleCouranteReponse.de(ecole.parametrer(requete.nom(), requete.sigle(),
        requete.fuseauHoraire(), requete.doubleAuthentification()));
  }
}
