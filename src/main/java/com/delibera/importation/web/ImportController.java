package com.delibera.importation.web;

import static com.delibera.importation.web.DocumentationImport.PROBLEME;
import static com.delibera.importation.web.DocumentationImport.TAG;
import static com.delibera.importation.web.DocumentationImport.TAG_DESCRIPTION;

import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.ImportService;
import com.delibera.importation.service.VuesImport.ApercuImport;
import com.delibera.importation.service.VuesImport.DonneesCorrection;
import com.delibera.importation.service.VuesImport.DonneesValidation;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import com.delibera.importation.service.VuesImport.ImportVue;
import com.delibera.importation.service.VuesImport.LigneCorrigee;
import com.delibera.importation.service.VuesImport.RapportImport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Import des données (CU03, CU07) : modèles, aperçu, validation, historique. */
@RestController
@RequestMapping("/api/v1/imports")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class ImportController {

  private final ImportService service;

  ImportController(ImportService service) {
    this.service = service;
  }

  @Operation(
      summary = "Téléverser un fichier et obtenir son aperçu",
      description = "CU03 (CU07 avec NOTES_RATTRAPAGE), étapes 2 et 3. Lit le fichier (.xlsx ou "
          + ".csv UTF-8, 10 Mo au plus), propose la correspondance des colonnes et liste les "
          + "anomalies. Rien d'autre n'est enregistré que l'import en attente, gardé 24 heures "
          + "(décision 0009). L'année doit être ouverte. Permission : DONNEES_IMPORTER, ou "
          + "RATTRAPAGE_SAISIR pour NOTES_RATTRAPAGE.")
  @ApiResponse(responseCode = "201", description = "Aperçu de l'import en attente",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de l'import"),
      content = @Content(schema = @Schema(implementation = ApercuImport.class)))
  @ApiResponse(responseCode = "400", description = "Fichier, type ou année absents",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : année inconnue "
          + "dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "413", description = "Fichier de plus de 10 Mo",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ANNEE_NON_OUVERTE, FORMAT_NON_RECONNU, "
          + "FICHIER_ILLISIBLE, FICHIER_VIDE, ENTETES_INVALIDES",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  ResponseEntity<ApercuImport> analyser(
      @Parameter(description = "Fichier .xlsx ou .csv") @RequestPart("fichier")
          MultipartFile fichier,
      @Parameter(description = "Type de données", example = "ETUDIANTS_INSCRIPTIONS")
          @RequestParam TypeDonneesImport type,
      @Parameter(description = "Année académique ouverte", example = "51")
          @RequestParam Long anneeId) {
    ApercuImport apercu = service.analyser(fichier, type, anneeId);
    URI uri = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/api/v1/imports/{id}").buildAndExpand(apercu.id()).toUri();
    return ResponseEntity.created(uri).body(apercu);
  }

  @Operation(
      summary = "Valider un aperçu et enregistrer les lignes",
      description = "CU03 (CU07), étape 4. Avec la correspondance choisie (vide : celle de "
          + "l'aperçu), contrôle chaque ligne et enregistre en une seule transaction les lignes "
          + "non exclues et sans anomalie ; le contenu du fichier est ensuite effacé. "
          + "Permission : celle du type de données de l'import.")
  @ApiResponse(responseCode = "200", description = "Rapport de l'import",
      content = @Content(schema = @Schema(implementation = RapportImport.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : import inconnu, "
          + "ou aperçu expiré (24 heures) : téléverser à nouveau le fichier",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "IMPORT_DEJA_VALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ANNEE_NON_OUVERTE, CORRESPONDANCE_INVALIDE, "
          + "COLONNE_OBLIGATOIRE_ABSENTE, TYPE_NON_DISPONIBLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{importId}/validation")
  RapportImport importer(
      @Parameter(description = "Identifiant de l'import en attente", example = "1001")
          @PathVariable Long importId,
      @Valid @RequestBody DonneesValidation donnees) {
    return service.importer(importId, donnees);
  }

  @Operation(
      summary = "Lire les lignes d'un aperçu, corrections comprises",
      description = "Décision 0049. Lignes du fichier, cellules corrigées appliquées, avec leurs "
          + "anomalies selon la correspondance donnée (vide : celle proposée par l'aperçu). "
          + "Permission : celle du type de données de l'import.")
  @ApiResponse(responseCode = "200", description = "Page de lignes")
  @ApiResponse(responseCode = "400", description = "Correspondance mal formée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : import inconnu, "
          + "ou aperçu expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "IMPORT_DEJA_VALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CORRESPONDANCE_INVALIDE, "
          + "COLONNE_OBLIGATOIRE_ABSENTE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{importId}/lignes")
  Page<LigneCorrigee> lignes(
      @Parameter(description = "Identifiant de l'import en attente", example = "1001")
          @PathVariable Long importId,
      @Parameter(description = "Seulement les lignes en anomalie", example = "false")
          @RequestParam(defaultValue = "false") boolean anomalies,
      @Parameter(description = "Correspondance, une entrée par colonne du modèle : "
          + "colonne:en-tête du fichier", example = "matricule:Matricule")
          @RequestParam(required = false) List<String> correspondance,
      @ParameterObject @PageableDefault(size = 50) Pageable page) {
    return service.lignes(importId, correspondance(correspondance), anomalies, page);
  }

  @Operation(
      summary = "Corriger des cellules d'un aperçu",
      description = "Décision 0049. N'importe quelle cellule se corrige avant la validation ; "
          + "la valeur du fichier annule la correction. Les lignes sont recontrôlées et l'aperçu "
          + "mis à jour est renvoyé. Journal : IMPORT_CORRIGE (positions seulement, jamais les "
          + "valeurs). Permission : celle du type de données de l'import.")
  @ApiResponse(responseCode = "200", description = "Aperçu mis à jour",
      content = @Content(schema = @Schema(implementation = ApercuImport.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : import inconnu, "
          + "ou aperçu expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "IMPORT_DEJA_VALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CORRECTION_INVALIDE (cellule absente du "
          + "fichier, plus de 2000 corrections), CORRESPONDANCE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PatchMapping("/{importId}/lignes")
  ApercuImport corriger(
      @Parameter(description = "Identifiant de l'import en attente", example = "1001")
          @PathVariable Long importId,
      @Valid @RequestBody DonneesCorrection donnees) {
    return service.corriger(importId, donnees);
  }

  /** « colonne:en-tête » → correspondance ; l'en-tête peut lui-même contenir « : ». */
  private static Map<String, String> correspondance(List<String> entrees) {
    Map<String, String> correspondance = new LinkedHashMap<>();
    for (String entree : entrees == null ? List.<String>of() : entrees) {
      int separateur = entree.indexOf(':');
      if (separateur <= 0) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "Correspondance mal formée : « colonne:en-tête » attendu.");
      }
      correspondance.put(entree.substring(0, separateur), entree.substring(separateur + 1));
    }
    return correspondance;
  }

  @Operation(
      summary = "Lister l'historique des imports",
      description = "CU03. Imports des types que l'utilisateur peut importer, les plus récents "
          + "d'abord ; sans le contenu des fichiers. Permission : DONNEES_IMPORTER ou "
          + "RATTRAPAGE_SAISIR.")
  @ApiResponse(responseCode = "200", description = "Page d'imports")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission DONNEES_IMPORTER ou "
          + "RATTRAPAGE_SAISIR absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<ImportVue> lister(
      @Parameter(description = "Type de données", example = "NOTES")
          @RequestParam(required = false) TypeDonneesImport type,
      @Parameter(description = "Année académique", example = "51")
          @RequestParam(required = false) Long anneeId,
      @ParameterObject @PageableDefault(sort = "dateImport", direction = Sort.Direction.DESC)
          Pageable page) {
    return service.lister(type, anneeId, page);
  }

  @Operation(
      summary = "Lire un import",
      description = "CU03. Métadonnées et compteurs, sans le contenu du fichier. Permission : "
          + "celle du type de données de l'import.")
  @ApiResponse(responseCode = "200", description = "Import trouvé",
      content = @Content(schema = @Schema(implementation = ImportVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : import inconnu dans "
          + "l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{importId}")
  ImportVue lire(
      @Parameter(description = "Identifiant de l'import", example = "1001")
          @PathVariable Long importId) {
    return service.lire(importId);
  }

  @Operation(
      summary = "Télécharger le modèle d'un type de données",
      description = "CU03, étape 1 ; BNF11. Ligne d'en-tête et ligne d'exemple fictive ; le "
          + "classeur décrit aussi chaque colonne. Modèles provisoires (décision 0009). "
          + "Permission : DONNEES_IMPORTER, ou RATTRAPAGE_SAISIR pour NOTES_RATTRAPAGE.")
  @ApiResponse(responseCode = "200", description = "Modèle (.xlsx ou .csv)",
      content = {
          @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml"
              + ".sheet", schema = @Schema(type = "string", format = "binary")),
          @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary"))})
  @ApiResponse(responseCode = "400", description = "Type ou format inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Permission du type de données absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/modeles/{type}")
  ResponseEntity<byte[]> modele(
      @Parameter(description = "Type de données", example = "NOTES")
          @PathVariable TypeDonneesImport type,
      @Parameter(description = "Format du fichier", example = "XLSX")
          @RequestParam(defaultValue = "XLSX") FormatModele format) {
    FichierModele fichier = service.modele(type, format);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(fichier.typeMime()))
        .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
            .filename(fichier.nom(), StandardCharsets.UTF_8).build().toString())
        .body(fichier.contenu());
  }
}
