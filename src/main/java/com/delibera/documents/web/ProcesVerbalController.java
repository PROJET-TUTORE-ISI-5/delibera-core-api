package com.delibera.documents.web;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.documents.service.DocumentService;
import com.delibera.documents.service.FichierDocument;
import com.delibera.documents.service.ProcesVerbalVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Procès-verbaux des délibérations (CU09, décision 0025). */
@RestController
@Tag(name = ProcesVerbalController.TAG, description = ProcesVerbalController.TAG_DESCRIPTION)
class ProcesVerbalController {

  /** Un seul tag pour tout le module (AGENT.md, section 5.1). */
  static final String TAG = "M8 – Documents";

  static final String TAG_DESCRIPTION = "Procès-verbaux de délibération (CU09) : génération en "
      + "PDF au modèle de l'école, versions conservées, empreintes SHA-256, signature du "
      + "président du jury ; listes par décision après la clôture (PDF, XLSX) ; relevés de "
      + "situation ; statistiques (CU10). Génération : "
      + "PV_GENERER ; consultation : PV_GENERER ou "
      + "DOSSIER_CONSULTER sur le niveau, ou membre du jury (A8).";

  static final String PROBLEME = "application/problem+json";

  static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

  private final DocumentService service;

  ProcesVerbalController(DocumentService service) {
    this.service = service;
  }

  @Operation(
      summary = "Générer le PV",
      description = "CU09. Nouvelle version du PV, au modèle de l'école, à partir des données "
          + "de la délibération (sans recalcul). Hors séance et avant la clôture (délibération "
          + "pré-délibérée ou rouverte), c'est un projet, qui ne se signe pas. La première "
          + "version reçoit un numéro (sigle-PV-année-compteur), repris par les suivantes ; "
          + "aucune version n'est supprimée. Permission : PV_GENERER. "
          + "Journal : PV_GENERE.")
  @ApiResponse(responseCode = "201", description = "Version générée",
      content = @Content(schema = @Schema(implementation = ProcesVerbalVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PV_GENERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PV_EN_COURS : génération simultanée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "TRANSITION_INTERDITE : avant la "
          + "pré-délibération ; PV_DEJA_SIGNE : dernière version signée, résultats inchangés",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/deliberations/{deliberationId}/proces-verbaux")
  @ResponseStatus(HttpStatus.CREATED)
  ProcesVerbalVue generer(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.genererPV(deliberationId);
  }

  @Operation(
      summary = "Versions du PV",
      description = "CU09. Versions du PV d'une délibération, la plus récente d'abord, avec "
          + "leurs empreintes et leur signature. Permission : PV_GENERER ou DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "Versions",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = ProcesVerbalVue.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permissions absentes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/deliberations/{deliberationId}/proces-verbaux")
  List<ProcesVerbalVue> lister(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId) {
    return service.procesVerbaux(deliberationId);
  }

  @Operation(
      summary = "Télécharger un PV",
      description = "CU09. PDF d'une version du PV, vérifié par son empreinte SHA-256. "
          + "Permission : PV_GENERER ou DOSSIER_CONSULTER.")
  @ApiResponse(responseCode = "200", description = "PDF",
      content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE,
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permissions absentes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PV_ALTERE : le fichier ne correspond plus "
          + "à son empreinte",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/proces-verbaux/{pvId}/fichier")
  ResponseEntity<byte[]> fichier(
      @Parameter(description = "Identifiant du PV", example = "3") @PathVariable Long pvId) {
    return telecharger(service.fichierPV(pvId));
  }

  private static ResponseEntity<byte[]> telecharger(FichierDocument fichier) {
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(fichier.typeMime()))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }

  @Operation(
      summary = "Listes par décision",
      description = "CU09. Après la clôture : liste des admis (admis et admis après rattrapage, "
          + "observation « Après rattrapage »), des admis sous condition (UE exigées), des "
          + "ajournés et des bloqués pour dette, par ordre alphabétique, avec les crédits "
          + "validés de l'année. Sans etat, toutes les listes (une section, ou une feuille XLSX, "
          + "par liste). Permission : PV_GENERER. Journal : LISTES_GENEREES.")
  @ApiResponse(responseCode = "200", description = "PDF ou XLSX",
      content = {
          @Content(mediaType = MediaType.APPLICATION_PDF_VALUE,
              schema = @Schema(type = "string", format = "binary")),
          @Content(mediaType = XLSX, schema = @Schema(type = "string", format = "binary"))})
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission PV_GENERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "LISTES_INDISPONIBLES : avant la clôture ; "
          + "LISTE_INCONNUE ; FORMAT_INCONNU",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/deliberations/{deliberationId}/listes")
  ResponseEntity<byte[]> listes(
      @Parameter(description = "Identifiant de la délibération", example = "12")
          @PathVariable Long deliberationId,
      @Parameter(description = "ADMIS, SOUS_CONDITION, AJOURNE ou BLOQUE_POUR_DETTE ; toutes "
          + "si absent") @RequestParam(required = false) EtatDecision etat,
      @Parameter(description = "pdf (par défaut) ou xlsx", example = "pdf")
          @RequestParam(required = false) String format) {
    return telecharger(service.listes(deliberationId, etat, format));
  }

  @Operation(
      summary = "Relevé de situation",
      description = "CU09. PDF d'une version de la situation d'un étudiant (celle en vigueur "
          + "sans version) : identité, synthèse (crédits, moyenne, résultat retenu, décision du "
          + "jury et sa date), UE par semestre avec sous-totaux, dettes, réclamation à l'origine "
          + "de la version. Provisoire avant la clôture. Document d'information : seul le PV "
          + "signé fait foi. Permission : DOSSIER_CONSULTER sur le niveau, ou membre du jury.")
  @ApiResponse(responseCode = "200", description = "PDF",
      content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE,
          schema = @Schema(type = "string", format = "binary")))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DOSSIER_CONSULTER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : situation ou "
          + "version inconnue",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/api/v1/situations/{situationId}/releve")
  ResponseEntity<byte[]> releve(
      @Parameter(description = "Une version quelconque de la situation de l'étudiant",
          example = "40") @PathVariable Long situationId,
      @Parameter(description = "Numéro de version (1, 2…) ; celle en vigueur si absent",
          example = "2") @RequestParam(required = false) Integer version) {
    return telecharger(service.releve(situationId, version));
  }

  @Operation(
      summary = "Signer le PV",
      description = "CU09. Enregistre la signature du président du jury sur la dernière "
          + "version du PV, pendant la séance ou après la clôture, si ses résultats n'ont pas "
          + "changé depuis la génération. Un PV signé ne change plus. Permission : PV_GENERER, "
          + "président du jury de la délibération. Journal : PV_SIGNE.")
  @ApiResponse(responseCode = "200", description = "PV signé",
      content = @Content(schema = @Schema(implementation = ProcesVerbalVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Pas président du jury",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "PV_ALTERE ; MODIFICATION_CONCURRENTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "PV_NON_SIGNABLE : projet, déjà signé, "
          + "version dépassée, délibération hors séance et non clôturée, ou résultats changés",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/api/v1/proces-verbaux/{pvId}/signature")
  ProcesVerbalVue signer(
      @Parameter(description = "Identifiant du PV", example = "3") @PathVariable Long pvId) {
    return service.signerPV(pvId);
  }
}
