package com.delibera.referentiel.web;

import com.delibera.referentiel.domaine.TypeSession;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Corps des requêtes d'écriture du référentiel (CU01). */
final class RequetesReferentiel {

  private RequetesReferentiel() {}

  @Schema(description = "Année académique à créer, en préparation")
  record CreerAnneeRequete(
      @Schema(description = "Code unique dans l'école", example = "2026-2027")
          @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 20, message = "Le code compte au plus 20 caractères.") String code,
      @Schema(example = "2026-10-01") @NotNull(message = "La date de début est obligatoire.")
          LocalDate dateDebut,
      @Schema(example = "2027-07-31") @NotNull(message = "La date de fin est obligatoire.")
          LocalDate dateFin) {}

  @Schema(description = "Semestre à ajouter à l'année")
  record SemestreRequete(
      @Schema(example = "Semestre 5") @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 100, message = "Le libellé compte au plus 100 caractères.") String libelle,
      @Schema(description = "Rang dans l'année, à partir de 1", example = "1")
          @Positive(message = "Le rang commence à 1.") int rang) {}

  @Schema(description = "Session d'évaluation à ajouter à l'année")
  record SessionRequete(
      @Schema(example = "NORMALE") @NotNull(message = "Le type est obligatoire.")
          TypeSession type,
      @Schema(example = "2027-01-15") @NotNull(message = "La date de début est obligatoire.")
          LocalDate dateDebut,
      @Schema(example = "2027-01-30") @NotNull(message = "La date de fin est obligatoire.")
          LocalDate dateFin) {}

  @Schema(description = "Code et libellé d'une filière, d'une spécialité, d'une UE ou d'un EC")
  record CodeLibelleRequete(
      @Schema(description = "Code unique dans l'école, clé des fichiers d'import",
          example = "ISI") @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 20, message = "Le code compte au plus 20 caractères.") String code,
      @Schema(example = "Ingénierie des systèmes d'information")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.")
          String libelle) {}

  @Schema(description = "Filière à créer, avec les niveaux de son cycle qu'elle couvre")
  record CreerFiliereRequete(
      @Schema(example = "ISI") @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 20, message = "Le code compte au plus 20 caractères.") String code,
      @Schema(example = "Ingénierie des systèmes d'information")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.")
          String libelle,
      @Schema(description = "Cycle (non modifiable ensuite)", example = "51")
          @NotNull(message = "Le cycle est obligatoire.") Long cycleId,
      @Schema(description = "Niveaux couverts, tous du cycle", example = "[153, 154, 155]")
          @NotEmpty(message = "Au moins un niveau.") List<@NotNull Long> niveauIds) {}

  @Schema(description = "Niveaux couverts par la filière, tous de son cycle")
  record NiveauxRequete(
      @Schema(example = "[153, 154, 155]") @NotEmpty(message = "Au moins un niveau.")
          List<@NotNull Long> niveauIds) {}

  @Schema(description = "Spécialité à créer dans une filière")
  record CreerSpecialiteRequete(
      @Schema(description = "Filière (non modifiable ensuite)", example = "101")
          @NotNull(message = "La filière est obligatoire.") Long filiereId,
      @Schema(example = "ISI-GL") @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 20, message = "Le code compte au plus 20 caractères.") String code,
      @Schema(example = "Génie logiciel") @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.")
          String libelle) {}
}
