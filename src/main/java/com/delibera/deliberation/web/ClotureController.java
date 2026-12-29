package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;
import com.delibera.deliberation.service.ClotureService;
import com.delibera.deliberation.service.ControlesDeliberation;
import com.delibera.deliberation.service.DonneesPV;
import com.delibera.deliberation.service.RapportCloture;
import com.delibera.deliberation.service.SyntheseDeliberation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Validation, clôture, publication et données du PV d'une délibération (CU08). */
@RestController
@RequestMapping("/api/v1/deliberations")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class ClotureController {

  private final ClotureService service;

  ClotureController(ClotureService service) {
    this.service = service;
  }

  @Operation(
      summary = "Synthèse avant la validation",
      description = "Inscrits, situations en vigueur, effectif par résultat retenu (décision du "
          + "jury, sinon proposition), décisions et relèvements ; dossiers à délibérer sans "
          + "décision et inscrits sans situation, qui bloquent la validation. Permission : "
          + "DOSSIER_CONSULTER sur le niveau, ou membre du jury (A8).")
  @ApiResponse(responseCode = "200", description = "Synthèse",
      content = @Content(schema = @Schema(implementation = SyntheseDeliberation.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou hors du périmètre et "
          + "du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/synthese")
  SyntheseDeliberation synthese(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.synthese(deliberationId);
  }

  @Operation(
      summary = "Contrôles de la prochaine étape (« Prêt à clôturer ? »)",
      description = "Selon le statut : ouverture de la séance (pré-délibération, jury, notes de "
          + "rattrapage signalées), clôture (dossiers en attente, inscrits sans situation, jury "
          + "au compte inactif ; avertissements : décisions écartées de la proposition, plus de "
          + "3 relèvements sur un étudiant) ou publication (PV signé et à jour). Le code d'un "
          + "contrôle bloquant est celui du refus de l'étape (décision 0046). Permission : "
          + "DOSSIER_CONSULTER ou PV_GENERER.")
  @ApiResponse(responseCode = "200", description = "Contrôles",
      content = @Content(schema = @Schema(implementation = ControlesDeliberation.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou hors du périmètre et "
          + "du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/controles")
  ControlesDeliberation controles(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.controles(deliberationId);
  }

  @Operation(
      summary = "Valider la délibération",
      description = "Refusée s'il reste un dossier à délibérer sans décision ou un inscrit sans "
          + "situation (DOSSIERS_EN_ATTENTE), ou un membre du jury au compte désactivé ou "
          + "détaché de l'école (JURY_INACTIF, décision 0046). Sinon la délibération passe CLOTUREE et les EC "
          + "validés deviennent des acquis (origine DELIBERATION, un par étudiant et par EC). "
          + "Les propositions sans décision valent décision (décision 0019). Délibération en "
          + "séance ou rouverte. Permission : DELIB_VALIDER (président du jury). Journal : "
          + "DELIBERATION_CLOTUREE.")
  @ApiResponse(responseCode = "200", description = "Délibération clôturée",
      content = @Content(schema = @Schema(implementation = RapportCloture.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni DELIB_VALIDER ni président du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "DOSSIERS_EN_ATTENTE, JURY_INACTIF, "
          + "TRANSITION_INTERDITE "
          + "(séance non ouverte) ou DELIBERATION_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/validation")
  RapportCloture valider(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.valider(deliberationId);
  }

  @Operation(
      summary = "Publier les résultats",
      description = "Publie les résultats d'une délibération clôturée et ouvre le délai de "
          + "réclamation (décision 0019). Une réouverture suivie d'une nouvelle clôture "
          + "demande une nouvelle publication. Refusée tant que la dernière version du PV, "
          + "générée après la clôture, n'est pas signée (PV_NON_SIGNE, décision 0046). "
          + "Permission : PV_GENERER. Journal : "
          + "RESULTATS_PUBLIES.")
  @ApiResponse(responseCode = "200", description = "Données du PV publiées",
      content = @Content(schema = @Schema(implementation = DonneesPV.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PV_GENERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "PV_NON_SIGNE, ou TRANSITION_INTERDITE : "
          + "délibération non clôturée ou déjà publiée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/publication")
  DonneesPV publier(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.publier(deliberationId);
  }

  @Operation(
      summary = "Données du PV",
      description = "Données que M8 met en page sans recalcul : règles figées, jury, synthèse, "
          + "résultats retenus de la version en vigueur par ordre alphabétique (astérisque : "
          + "décision du jury différente de la proposition, ou relèvement), annexes des "
          + "décisions et des relèvements. Permission : PV_GENERER.")
  @ApiResponse(responseCode = "200", description = "Données du PV",
      content = @Content(schema = @Schema(implementation = DonneesPV.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PV_GENERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE : pré-délibération non "
          + "lancée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/pv/donnees")
  DonneesPV donneesPV(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.donneesPV(deliberationId);
  }
}
