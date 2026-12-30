package com.delibera.importation.service;

import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.domaine.StatutImport;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.ImportFichierRepository.ResumeImport;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vues et données de l'import (CU03, CU07) échangées entre le service et les routes. Construites
 * dans la transaction du service : aucune entité ne sort du module. Les exemples sont fictifs.
 */
public final class VuesImport {

  private VuesImport() {}

  /** Colonne du modèle d'un type de données. */
  @Schema(description = "Colonne du modèle d'un type de données (modèles provisoires, "
      + "décision 0009)")
  public record ColonneVue(
      @Schema(description = "Nom de la colonne dans le modèle", example = "matricule")
          String nom,
      @Schema(description = "Contenu attendu", example = "Matricule de l'étudiant")
          String description,
      @Schema(description = "Valeur obligatoire sur chaque ligne", example = "true")
          boolean obligatoire,
      @Schema(description = "Exemple fictif", example = "ETU-0001") String exemple) {

    static ColonneVue de(ColonneModele colonne) {
      return new ColonneVue(colonne.nom(), colonne.description(), colonne.obligatoire(),
          colonne.exemple());
    }
  }

  /** Anomalie d'une ligne du fichier (SPEC M5, section 7). */
  @Schema(description = "Anomalie d'une ligne du fichier")
  public record AnomalieVue(
      @Schema(description = "Numéro de la ligne dans le fichier (1 : ligne d'en-tête)",
          example = "7") int ligne,
      @Schema(description = "Colonne du modèle concernée, ou null", example = "matricule")
          String colonne,
      @Schema(description = "Code stable de l'anomalie", example = "VALEUR_OBLIGATOIRE")
          String code,
      @Schema(description = "Explication pour le gestionnaire",
          example = "Valeur obligatoire absente : matricule.") String message) {}

  /** Ligne du fichier telle qu'elle a été lue, dans l'ordre des colonnes du fichier. */
  @Schema(description = "Ligne du fichier, dans l'ordre des colonnes du fichier")
  public record LigneApercu(
      @Schema(description = "Numéro de la ligne dans le fichier", example = "2") int numero,
      @Schema(description = "Valeurs, dans l'ordre des colonnes du fichier",
          example = "[\"ETU-0001\", \"Exemple\", \"Alice\"]") List<String> valeurs) {}

  /** Aperçu d'un fichier téléversé, avant tout enregistrement (CU03, étape 3). */
  @Schema(description = "Aperçu d'un fichier téléversé : rien n'est encore enregistré")
  public record ApercuImport(
      @Schema(description = "Identifiant de l'import en attente", example = "1001") Long id,
      @Schema(description = "Type de données", example = "ETUDIANTS_INSCRIPTIONS")
          TypeDonneesImport type,
      @Schema(description = "Nom du fichier téléversé", example = "etudiants-ing1.xlsx")
          String nomFichier,
      @Schema(description = "Année académique", example = "51") Long anneeId,
      @Schema(description = "En-têtes du fichier, dans leur ordre",
          example = "[\"matricule\", \"nom\", \"prenom\"]") List<String> colonnesFichier,
      @Schema(description = "Colonnes du modèle") List<ColonneVue> colonnesModele,
      @Schema(description = "Correspondance proposée : colonne du modèle → en-tête du fichier",
          example = "{\"matricule\": \"matricule\"}") Map<String, String> correspondance,
      @Schema(description = "Colonnes obligatoires du modèle sans en-tête correspondant",
          example = "[]") List<String> colonnesManquantes,
      @Schema(description = "Premières lignes du fichier (20 au plus)")
          List<LigneApercu> premieresLignes,
      @Schema(description = "Nombre de lignes de données", example = "120") int nbLignes,
      @Schema(description = "Anomalies détectées avec la correspondance proposée")
          List<AnomalieVue> anomalies,
      @Schema(description = "Un fichier identique (même empreinte SHA-256) a déjà été importé",
          example = "false") boolean dejaImporte,
      @Schema(description = "Fin de conservation de l'aperçu (UTC)",
          example = "2026-12-19T10:00:00") LocalDateTime expireLe,
      @Schema(description = "Cellules corrigées dans l'aperçu (décision 0049)", example = "0")
          int nbCorrections) {}

  /** Cellule à corriger dans l'aperçu (décision 0049). */
  @Schema(description = "Correction d'une cellule de l'aperçu")
  public record CorrectionSaisie(
      @Schema(description = "Numéro de la ligne dans le fichier (2 : première ligne de données)",
          example = "7") @Min(2) int ligne,
      @Schema(description = "Position de la colonne dans le fichier, à partir de 0", example = "3")
          @Min(0) int colonne,
      @Schema(description = "Nouvelle valeur ; la valeur du fichier annule la correction",
          example = "12,5") @NotNull @Size(max = 1000) String valeur) {}

  /** Corrections à enregistrer, et correspondance avec laquelle recontrôler les lignes. */
  @Schema(description = "Corrections de cellules de l'aperçu")
  public record DonneesCorrection(
      @Schema(description = "Cellules à corriger") @NotNull @Size(min = 1, max = 500)
          List<@Valid CorrectionSaisie> corrections,
      @Schema(description = "Colonne du modèle → en-tête du fichier ; vide : correspondance "
          + "proposée par l'aperçu", example = "{\"matricule\": \"Matricule\"}")
          @Size(max = 50) Map<String, String> correspondance) {

    public DonneesCorrection {
      corrections = corrections == null ? List.of() : List.copyOf(corrections);
      correspondance = correspondance == null ? Map.of() : Map.copyOf(correspondance);
    }
  }

  /** Ligne de l'aperçu, corrections comprises, avec ses anomalies (décision 0049). */
  @Schema(description = "Ligne de l'aperçu, corrections appliquées")
  public record LigneCorrigee(
      @Schema(description = "Numéro de la ligne dans le fichier", example = "7") int numero,
      @Schema(description = "Valeurs, dans l'ordre des colonnes du fichier, corrections "
          + "appliquées") List<String> valeurs,
      @Schema(description = "Valeur du fichier des cellules corrigées, par position de colonne",
          example = "{\"3\": \"21\"}") Map<Integer, String> valeursFichier,
      @Schema(description = "Anomalies de la ligne") List<AnomalieVue> anomalies) {}

  /** Correspondance validée par le gestionnaire et lignes qu'il exclut (CU03, étape 4). */
  @Schema(description = "Validation d'un aperçu : correspondance des colonnes et lignes exclues")
  public record DonneesValidation(
      @Schema(description = "Colonne du modèle → en-tête du fichier ; vide : correspondance "
          + "proposée par l'aperçu", example = "{\"matricule\": \"Matricule\"}")
          @Size(max = 50) Map<String, String> correspondance,
      @Schema(description = "Numéros des lignes à ne pas importer", example = "[7, 12]")
          Set<Integer> lignesExclues) {

    public DonneesValidation {
      correspondance = correspondance == null ? Map.of() : Map.copyOf(correspondance);
      lignesExclues = lignesExclues == null ? Set.of() : Set.copyOf(lignesExclues);
    }
  }

  /** Rapport d'un import validé (CU03, étape 4). */
  @Schema(description = "Rapport d'un import validé")
  public record RapportImport(
      @Schema(description = "Identifiant de l'import", example = "1001") Long id,
      @Schema(description = "Lignes de données lues", example = "120") int lignesLues,
      @Schema(description = "Lignes enregistrées", example = "117") int importees,
      @Schema(description = "Lignes exclues par le gestionnaire", example = "1") int exclues,
      @Schema(description = "Lignes non enregistrées pour anomalie", example = "2")
          int enAnomalie,
      @Schema(description = "Anomalies des lignes non exclues") List<AnomalieVue> anomalies) {}

  /** Import de l'historique : métadonnées, sans contenu. */
  @Schema(description = "Import de l'historique (métadonnées, sans le contenu du fichier)")
  public record ImportVue(
      @Schema(example = "1001") Long id,
      @Schema(example = "NOTES") TypeDonneesImport type,
      @Schema(example = "notes-ing1-s1.xlsx") String nomFichier,
      @Schema(example = "51") Long anneeId,
      @Schema(example = "VALIDE") StatutImport statut,
      @Schema(description = "Téléversement (UTC)", example = "2026-12-18T10:00:00")
          LocalDateTime dateImport,
      @Schema(description = "Validation (UTC), null en attente", example = "2026-12-18T10:05:00")
          LocalDateTime dateValidation,
      @Schema(description = "Fin de conservation de l'aperçu (UTC), null une fois validé")
          LocalDateTime expireLe,
      @Schema(example = "120") int nbLignes,
      @Schema(example = "117") int nbImportees,
      @Schema(example = "1") int nbExclues,
      @Schema(description = "Lignes en anomalie", example = "2") int nbAnomalies,
      @Schema(description = "Cellules corrigées dans l'aperçu (décision 0049)", example = "0")
          int nbCorrections) {

    static ImportVue de(ResumeImport i) {
      return new ImportVue(i.getId(), i.getTypeDonnees(), i.getNomFichier(), i.getAnneeId(),
          i.getStatut(), i.getDateImport(), i.getDateValidation(),
          i.getStatut() == StatutImport.EN_ATTENTE
              ? i.getDateImport().plus(ImportFichier.DUREE_ATTENTE) : null,
          i.getNbLignes(), i.getNbImportees(), i.getNbExclues(), i.getNbAnomalies(),
          i.getNbCorrections());
    }

    static ImportVue de(ImportFichier i) {
      return new ImportVue(i.getId(), i.getTypeDonnees(), i.getNomFichier(), i.getAnneeId(),
          i.getStatut(), i.getDateImport(), i.getDateValidation(), i.expireLe(),
          i.getNbLignes(), i.getNbImportees(), i.getNbExclues(), i.getNbAnomalies(),
          i.getNbCorrections());
    }
  }

  /** Format du modèle téléchargeable. */
  public enum FormatModele {
    XLSX,
    CSV
  }

  /** Fichier du modèle d'un type de données. */
  public record FichierModele(String nom, String typeMime, byte[] contenu) {}
}
