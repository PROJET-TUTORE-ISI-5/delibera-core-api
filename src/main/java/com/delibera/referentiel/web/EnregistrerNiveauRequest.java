package com.delibera.referentiel.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Création ou remplacement d'un niveau de l'école")
record EnregistrerNiveauRequest(
    @Schema(description = "Code unique dans l'école, clé des fichiers d'import", example = "ING3")
        @NotBlank(message = "Le code est obligatoire.")
        @Size(max = 20, message = "Le code compte au plus 20 caractères.")
        String code,
    @Schema(description = "Numéro du niveau dans son cycle", example = "3")
        @NotNull(message = "Le numéro est obligatoire.")
        Integer numero,
    @Schema(description = "Libellé du niveau", example = "Ing 3")
        @NotBlank(message = "Le libellé est obligatoire.")
        @Size(max = 150, message = "Le libellé compte au plus 150 caractères.")
        String libelle,
    @Schema(description = "Le niveau délivre un diplôme (indépendant du niveau suivant)",
        example = "false")
        @NotNull(message = "Le caractère diplômant est obligatoire.")
        Boolean diplomant,
    @Schema(description = "Cycle du niveau", example = "51")
        @NotNull(message = "Le cycle est obligatoire.")
        Long cycleId,
    @Schema(description = "Niveau suivant dans le parcours, éventuellement d'un autre cycle ; "
        + "absent pour une sortie de parcours", example = "152", nullable = true)
        Long niveauSuivantId) {}
