package com.delibera.deliberation.web;

import static com.delibera.deliberation.web.DocumentationDeliberation.PROBLEME;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG;
import static com.delibera.deliberation.web.DocumentationDeliberation.TAG_DESCRIPTION;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.service.DossierService;
import com.delibera.deliberation.service.DossierVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dossiers en séance : consultation, décisions du jury, relèvements (CU05, CU06). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class DossierController {

  private final DossierService service;

  DossierController(DossierService service) {
    this.service = service;
  }

  @Operation(
      summary = "Lire le dossier d'un étudiant",
      description = "Une version de la situation : résultats des UE et des EC, dettes, "
          + "proposition et explication, options de relèvement (A6), UE prioritaires (A7), "
          + "décision du jury, relèvements et liste des versions. Permission : "
          + "DOSSIER_CONSULTER sur le niveau, ou membre du jury (A8).")
  @ApiResponse(responseCode = "200", description = "Dossier",
      content = @Content(schema = @Schema(implementation = DossierVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission absente, ou hors du périmètre "
          + "et du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/situations/{situationId}")
  DossierVue dossier(
      @Parameter(description = "Identifiant de la situation (une version)", example = "301")
          @PathVariable Long situationId) {
    return service.dossier(situationId);
  }

  @Operation(
      summary = "Statuer sur un dossier",
      description = "Décision du jury sur la proposition de la version en vigueur : ADMIS, "
          + "AJOURNE ou SOUS_CONDITION (avec les UE exigées, non validées), ou confirmation de "
          + "la proposition. Le jury peut changer toute proposition, motif obligatoire "
          + "(décision 0021). Une seconde décision remplace la première. Délibération en "
          + "séance ou rouverte. Permission : DOSSIER_STATUER, membre du jury (A8). Journal : "
          + "DECISION_JURY (proposition et décision, T08).")
  @ApiResponse(responseCode = "200", description = "Dossier avec la décision",
      content = @Content(schema = @Schema(implementation = DossierVue.class)))
  @ApiResponse(responseCode = "400", description = "État ou verrou absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Pas membre du jury de la délibération",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "MODIFICATION_CONCURRENTE : la situation a "
          + "changé (autre décision, relèvement) ; recharger le dossier",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE, DECISION_INVALIDE, "
          + "UE_EXIGEES_INCOHERENTES, TRANSITION_INTERDITE (séance non ouverte) ou "
          + "DELIBERATION_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/propositions/{propositionId}/decision")
  DossierVue statuer(
      @Parameter(description = "Identifiant de la proposition", example = "301")
          @PathVariable Long propositionId,
      @Valid @RequestBody DecisionRequete requete) {
    return service.statuer(propositionId, requete.etat(), requete.motif(),
        requete.maquetteUeIds(), requete.verrou());
  }

  @Operation(
      summary = "Confirmer des propositions en lot",
      description = "Confirme d'un coup les propositions sélectionnées, avec un motif commun "
          + "(BF12, décision 0019) : chacune doit être en vigueur, non A_DELIBERER et sans "
          + "décision. Tout ou rien. Permission : DOSSIER_STATUER, membre du jury (A8). "
          + "Journal : une entrée DECISION_JURY par dossier.")
  @ApiResponse(responseCode = "200", description = "Nombre de décisions enregistrées",
      content = @Content(schema = @Schema(implementation = ResultatLot.class)))
  @ApiResponse(responseCode = "400", description = "Propositions absentes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Pas membre du jury de la délibération",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "MODIFICATION_CONCURRENTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE, DECISION_INVALIDE (avec "
          + "la liste des propositions refusées), TRANSITION_INTERDITE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/deliberations/{deliberationId}/decisions")
  ResultatLot confirmerEnLot(
      @Parameter(description = "Identifiant de la délibération", example = "7")
          @PathVariable Long deliberationId,
      @Valid @RequestBody LotRequete requete) {
    return new ResultatLot(service.confirmerEnLot(deliberationId, requete.propositionIds(),
        requete.motif()));
  }

  @Operation(
      summary = "Relever une note",
      description = "Relève la note d'un EC non validé de la version en vigueur, vers une note "
          + "plus haute et au plus 20, motif obligatoire (décision 0021). La note d'origine ne "
          + "change pas (BNF04) : la situation est recalculée dans une nouvelle version, la "
          + "précédente reste consultable. Permission : DOSSIER_STATUER, membre du jury (A8). "
          + "Journal : RELEVEMENT_NOTE (ancienne et nouvelle valeur, motif).")
  @ApiResponse(responseCode = "200", description = "Dossier de la nouvelle version",
      content = @Content(schema = @Schema(implementation = DossierVue.class)))
  @ApiResponse(responseCode = "400", description = "Note ou verrou absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Pas membre du jury de la délibération",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "MODIFICATION_CONCURRENTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "RELEVEMENT_INVALIDE (EC validé, note non "
          + "supérieure ou au-delà de 20), MOTIF_OBLIGATOIRE, TRANSITION_INTERDITE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/resultats-ec/{resultatEcId}/relevement")
  DossierVue relever(
      @Parameter(description = "Identifiant du résultat d'EC", example = "301")
          @PathVariable Long resultatEcId,
      @Valid @RequestBody RelevementRequete requete) {
    return service.relever(resultatEcId, requete.nouvelleNote(), requete.motif(),
        requete.verrou());
  }

  @Schema(description = "Décision du jury")
  record DecisionRequete(
      @Schema(description = "Décision") @NotNull(message = "La décision est obligatoire.")
          EtatDecision etat,
      @Schema(description = "Motif", example = "Assiduité et progression au second semestre")
          String motif,
      @Schema(description = "UE exigées (maquettes), pour SOUS_CONDITION seulement",
          example = "[41]") List<Long> maquetteUeIds,
      @Schema(description = "Verrou de la situation lue", example = "0")
          @NotNull(message = "Le verrou est obligatoire.") Integer verrou) {}

  @Schema(description = "Propositions à confirmer")
  record LotRequete(
      @Schema(description = "Propositions", example = "[301, 302]")
          @NotEmpty(message = "Au moins une proposition.")
          List<@NotNull(message = "Une proposition est vide.") Long> propositionIds,
      @Schema(description = "Motif commun", example = "Propositions conformes au règlement")
          String motif) {}

  @Operation(
      summary = "Recalculer un dossier",
      description = "Pendant une réouverture, après l'import d'une note corrigée (M5) : "
          + "nouvelle version de la situation avec les notes actuelles, les "
          + "relèvements et la règle figée ; le jury statue ensuite sur sa "
          + "proposition. Membre du jury (DOSSIER_STATUER) ou PREDELIB_LANCER ; motif"
          + " obligatoire (décision 0023). Journal : RECALCUL_SITUATION.")
  @ApiResponse(responseCode = "200", description = "Dossier de la nouvelle version",
      content = @Content(schema = @Schema(implementation = DossierVue.class)))
  @ApiResponse(responseCode = "400", description = "Champs obligatoires absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Ni membre du jury ni PREDELIB_LANCER",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "MODIFICATION_CONCURRENTE : la situation a "
          + "changé ; recharger le dossier",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE (hors réouverture) ou "
          + "MOTIF_OBLIGATOIRE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/situations/{situationId}/recalcul")
  DossierVue recalculer(
      @Parameter(description = "Identifiant de la situation en vigueur", example = "301")
          @PathVariable Long situationId,
      @Valid @RequestBody RecalculRequete requete) {
    return service.recalculer(situationId, requete.motif(), requete.verrou());
  }

  @Schema(description = "Recalcul d'un dossier")
  record RecalculRequete(
      @Schema(description = "Motif", example = "Note d'examen corrigée et réimportée")
          String motif,
      @Schema(description = "Verrou de la situation lue", example = "0")
          @NotNull(message = "Le verrou est obligatoire.") Integer verrou) {}

  @Schema(description = "Relèvement d'une note")
  record RelevementRequete(
      @Schema(description = "Nouvelle note sur 20", example = "10.00")
          @NotNull(message = "La nouvelle note est obligatoire.") BigDecimal nouvelleNote,
      @Schema(description = "Motif", example = "Erreur de report constatée par le jury")
          String motif,
      @Schema(description = "Verrou de la situation lue", example = "0")
          @NotNull(message = "Le verrou est obligatoire.") Integer verrou) {}

  @Schema(description = "Résultat d'une confirmation en lot")
  record ResultatLot(@Schema(description = "Décisions enregistrées") int decisions) {}
}
