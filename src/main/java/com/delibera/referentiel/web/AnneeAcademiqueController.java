package com.delibera.referentiel.web;

import static com.delibera.referentiel.web.DocumentationReferentiel.PROBLEME;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG;
import static com.delibera.referentiel.web.DocumentationReferentiel.TAG_DESCRIPTION;

import com.delibera.referentiel.service.AnneeAcademiqueService;
import com.delibera.referentiel.service.VuesReferentiel.AnneeVue;
import com.delibera.referentiel.service.VuesReferentiel.SemestreVue;
import com.delibera.referentiel.service.VuesReferentiel.SessionVue;
import com.delibera.referentiel.web.RequetesReferentiel.CreerAnneeRequete;
import com.delibera.referentiel.web.RequetesReferentiel.SemestreRequete;
import com.delibera.referentiel.web.RequetesReferentiel.SessionRequete;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Années académiques, semestres et sessions d'évaluation (CU01, BF01).
 *
 * <p>Lecture : utilisateur authentifié de l'école ; écriture : {@code REFERENTIEL_GERER}.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class AnneeAcademiqueController {

  private final AnneeAcademiqueService service;

  AnneeAcademiqueController(AnneeAcademiqueService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lister les années académiques",
      description = "CU01, BF01. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Page d'années")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/annees-academiques")
  Page<AnneeVue> lister(@ParameterObject Pageable page) {
    return service.lister(page);
  }

  @Operation(
      summary = "Lire une année académique",
      description = "CU01, BF01. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Année trouvée",
      content = @Content(schema = @Schema(implementation = AnneeVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/annees-academiques/{anneeId}")
  AnneeVue lire(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.lire(anneeId);
  }

  @Operation(
      summary = "Créer une année académique",
      description = "CU01, BF01. L'année est créée en préparation ; la date de début "
          + "précède la date de fin. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Année créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = AnneeVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_ANNEE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "DATES_INVALIDES",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques")
  ResponseEntity<AnneeVue> creer(@Valid @RequestBody CreerAnneeRequete requete) {
    AnneeVue annee = service.creer(requete.code(), requete.dateDebut(),
        requete.dateFin());
    return cree(annee.id(), annee);
  }

  @Operation(
      summary = "Ouvrir une année académique",
      description = "CU01, BF01. Passe l'année de EN_PREPARATION à OUVERTE ; la "
          + "transition est journalisée. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Année au nouveau statut",
      content = @Content(schema = @Schema(implementation = AnneeVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "TRANSITION_ANNEE_INVALIDE : l'année n'est pas au statut "
          + "EN_PREPARATION",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques/{anneeId}/ouverture")
  AnneeVue ouvrir(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.ouvrir(anneeId);
  }

  @Operation(
      summary = "Clôturer une année académique",
      description = "CU01, BF01. Passe l'année de OUVERTE à CLOTUREE ; la transition "
          + "est journalisée. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Année au nouveau statut",
      content = @Content(schema = @Schema(implementation = AnneeVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "TRANSITION_ANNEE_INVALIDE : l'année n'est pas au statut OUVERTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques/{anneeId}/cloture")
  AnneeVue cloturer(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.cloturer(anneeId);
  }

  @Operation(
      summary = "Archiver une année académique",
      description = "CU01, BF01. Passe l'année de CLOTUREE à ARCHIVEE ; la transition "
          + "est journalisée. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "200", description = "Année au nouveau statut",
      content = @Content(schema = @Schema(implementation = AnneeVue.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "TRANSITION_ANNEE_INVALIDE : l'année n'est pas au statut CLOTUREE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques/{anneeId}/archivage")
  AnneeVue archiver(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.archiver(anneeId);
  }

  @Operation(
      summary = "Lister les semestres d'une année",
      description = "CU01. Par rang. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Semestres de l'année")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/annees-academiques/{anneeId}/semestres")
  List<SemestreVue> semestres(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.semestres(anneeId);
  }

  @Operation(
      summary = "Ajouter un semestre à une année",
      description = "CU01. Le rang est unique dans l'année ; une année clôturée ou "
          + "archivée ne change plus. Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Semestre créé",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = SemestreVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "RANG_SEMESTRE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, RANG_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques/{anneeId}/semestres")
  ResponseEntity<SemestreVue> ajouterSemestre(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId,
      @Valid @RequestBody SemestreRequete requete) {
    SemestreVue semestre = service.ajouterSemestre(anneeId, requete.libelle(),
        requete.rang());
    return cree(semestre.id(), semestre);
  }

  @Operation(
      summary = "Lister les sessions d'évaluation d'une année",
      description = "CU01. Par date de début. Permission : authentifié.")
  @ApiResponse(responseCode = "200", description = "Sessions de l'année")
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/annees-academiques/{anneeId}/sessions-evaluation")
  List<SessionVue> sessions(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId) {
    return service.sessions(anneeId);
  }

  @Operation(
      summary = "Ajouter une session d'évaluation à une année",
      description = "CU01. Une session NORMALE et une RATTRAPAGE au plus par année. "
          + "Permission : REFERENTIEL_GERER.")
  @ApiResponse(responseCode = "201", description = "Session créée",
      headers = @Header(name = HttpHeaders.LOCATION,
          description = "URI de l'objet créé"),
      content = @Content(schema = @Schema(implementation = SessionVue.class)))
  @ApiResponse(responseCode = "400",
      description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401",
      description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "Permission REFERENTIEL_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : année inconnue dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "SESSION_DEJA_DEFINIE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "ANNEE_NON_MODIFIABLE, DATES_INVALIDES",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/annees-academiques/{anneeId}/sessions-evaluation")
  ResponseEntity<SessionVue> ajouterSession(
      @Parameter(description = "Identifiant de l'année", example = "1")
          @PathVariable Long anneeId,
      @Valid @RequestBody SessionRequete requete) {
    SessionVue session = service.ajouterSession(anneeId, requete.type(),
        requete.dateDebut(), requete.dateFin());
    return cree(session.id(), session);
  }

  /** Réponse 201 avec l'URI de l'objet créé, sous la route courante. */
  private static <T> ResponseEntity<T> cree(Long id, T corps) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(id).toUri();
    return ResponseEntity.created(emplacement).body(corps);
  }
}
