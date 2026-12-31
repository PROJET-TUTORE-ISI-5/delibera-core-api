package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.CompteDesignable;
import com.delibera.deliberation.service.DeliberationService;
import com.delibera.deliberation.service.DeliberationVue;
import com.delibera.deliberation.service.RapportPreDeliberation;
import com.delibera.deliberation.service.SituationVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Délibérations : création, pré-délibération, consultation (CU04). */
@RestController
@RequestMapping("/api/v1/deliberations")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class DeliberationController {

  private final DeliberationService service;

  DeliberationController(DeliberationService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les délibérations",
      description = "Délibérations de l'école que l'utilisateur peut consulter "
          + "(DOSSIER_CONSULTER sur leur niveau, par un rôle ou comme membre de leur jury, ou "
          + "JURY_CONSTITUER sur leur niveau, décision 0030), "
          + "l'année la plus récente d'abord, puis par niveau. Filtres facultatifs.")
  @ApiResponse(responseCode = "200", description = "Délibérations")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Compte de la plateforme (BNF13)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  List<DeliberationVue> lister(
      @Parameter(description = "Année académique", example = "51")
          @RequestParam(required = false) Long anneeId,
      @Parameter(description = "Niveau", example = "11")
          @RequestParam(required = false) Long niveauId,
      @Parameter(description = "Statut") @RequestParam(required = false)
          StatutDeliberation statut) {
    return service.lister(anneeId, niveauId, statut);
  }

  @Operation(
      summary = "Créer une délibération",
      description = "Délibération d'une année ouverte et d'un niveau, au statut "
          + "EN_PREPARATION ; une seule par année et par niveau (décision 0019). Permission : "
          + "PREDELIB_LANCER sur le niveau (A8). Journal : DELIBERATION_CREEE.")
  @ApiResponse(responseCode = "201", description = "Délibération créée",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "400", description = "Année ou niveau absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : année ou niveau "
          + "inconnus dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "DELIBERATION_EXISTANTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ANNEE_NON_OUVERTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<DeliberationVue> creer(@Valid @RequestBody CreationRequete requete) {
    DeliberationVue vue = service.creer(requete.anneeId(), requete.niveauId());
    return ResponseEntity.created(URI.create("/api/v1/deliberations/" + vue.id())).body(vue);
  }

  @Operation(
      summary = "Lire une délibération",
      description = "Statut, dates, jury et versions figées des paramètres et des règles. "
          + "Permission : DOSSIER_CONSULTER ou JURY_CONSTITUER sur le niveau (A8, décision "
          + "0030).")
  @ApiResponse(responseCode = "200", description = "Délibération",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}")
  DeliberationVue lire(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.lire(deliberationId);
  }

  @Operation(
      summary = "Comptes désignables dans le jury",
      description = "CU17. Comptes actifs de l'école, par nom puis prénom, pour composer le "
          + "jury de cette délibération : identifiant, nom complet, adresse. Permission : "
          + "JURY_CONSTITUER sur le niveau (A8), sans UTILISATEUR_GERER (décision 0030).")
  @ApiResponse(responseCode = "200", description = "Comptes actifs de l'école")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/comptes-designables")
  List<CompteDesignable> comptesDesignables(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.comptesDesignables(deliberationId);
  }

  @Operation(
      summary = "Constituer le jury",
      description = "Exactement un président et au moins un membre, comptes actifs de l'école, "
          + "chacun une seule fois (CU17). Remplace la composition : une personne déjà "
          + "désignée garde sa date de désignation, sauf si sa qualité change. Les personnes "
          + "nouvellement désignées, ou dont la qualité change, reçoivent un courriel. Possible "
          + "tant que la délibération n'est pas clôturée. Permission : JURY_CONSTITUER sur le "
          + "niveau (A8). Journal : JURY_CONSTITUE.")
  @ApiResponse(responseCode = "200", description = "Délibération avec son jury",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "400", description = "Président ou membres absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "JURY_INVALIDE (pas de membre, personne "
          + "désignée deux fois, compte inactif ou d'une autre école) ou "
          + "DELIBERATION_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/{deliberationId}/jury")
  DeliberationVue constituerJury(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId,
      @Valid @RequestBody JuryRequete requete) {
    return service.constituerJury(deliberationId, requete.presidentId(), requete.membreIds());
  }

  @Operation(
      summary = "Ouvrir la séance",
      description = "PRE_DELIBEREE → EN_SEANCE, jury constitué, aucune note de rattrapage "
          + "signalée en attente (NOTES_SIGNALEES, décision 0046). Ensuite, la pré-délibération "
          + "ne se relance plus. Permission : président du jury (DELIB_VALIDER) ou gestionnaire "
          + "(PREDELIB_LANCER sur le niveau), décision 0019. Journal : SEANCE_OUVERTE.")
  @ApiResponse(responseCode = "200", description = "Délibération en séance",
      content = @Content(schema = @Schema(implementation = DeliberationVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni président du jury, ni PREDELIB_LANCER "
          + "sur le niveau",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE (pas pré-délibérée), "
          + "JURY_INVALIDE (jury non constitué), NOTES_SIGNALEES ou DELIBERATION_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/seance")
  DeliberationVue ouvrirSeance(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.ouvrirSeance(deliberationId);
  }

  @Operation(
      summary = "Lancer la pré-délibération",
      description = "Fige au premier lancement le jeu de paramètres et les règles actives du "
          + "niveau (T09), calcule la situation de chaque inscrit (M6) et l'enregistre comme "
          + "nouvelle version en vigueur, par lots de 50 (A1). Un étudiant qu'aucune règle ne "
          + "couvre est signalé, sans situation. Relançable tant que la séance n'est pas "
          + "ouverte (notes de rattrapage). Permission : PREDELIB_LANCER sur le niveau (A8). "
          + "Journal : PRE_DELIBERATION.")
  @ApiResponse(responseCode = "200", description = "Résultat du lancement",
      content = @Content(schema = @Schema(implementation = RapportPreDeliberation.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "AUCUN_PARAMETRE_ACTIF, "
          + "DELIBERATION_NON_MODIFIABLE (clôturée) ou TRANSITION_INTERDITE (séance ouverte)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{deliberationId}/pre-deliberation")
  RapportPreDeliberation lancer(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId) {
    return service.lancerPreDeliberation(deliberationId);
  }

  @Operation(
      summary = "Lister les situations en vigueur",
      description = "Situation en vigueur de chaque étudiant, avec sa proposition et son "
          + "explication, filtrée par état proposé. Permission : DOSSIER_CONSULTER sur le "
          + "niveau (A8).")
  @ApiResponse(responseCode = "200", description = "Situations")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou niveau hors du "
          + "périmètre",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{deliberationId}/situations")
  List<SituationVue> situations(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId,
      @Parameter(description = "État proposé") @RequestParam(required = false)
          EtatDecision etat) {
    return service.situations(deliberationId, etat);
  }

  @Schema(description = "Composition du jury")
  record JuryRequete(
      @Schema(description = "Compte du président", example = "12")
          @NotNull(message = "Le président est obligatoire.") Long presidentId,
      @Schema(description = "Comptes des membres, au moins un", example = "[13, 14]")
          @NotEmpty(message = "Le jury doit avoir au moins un membre.")
          List<@NotNull(message = "Un membre est vide.") Long> membreIds) {}

  @Schema(description = "Délibération à créer")
  record CreationRequete(
      @Schema(description = "Année académique ouverte", example = "51")
          @NotNull(message = "L'année est obligatoire.") Long anneeId,
      @Schema(description = "Niveau", example = "11")
          @NotNull(message = "Le niveau est obligatoire.") Long niveauId) {}
}
