package com.delibera.referentiel.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Création ou remplacement d'un cycle de l'école")
record EnregistrerCycleRequest(
    @Schema(description = "Code unique dans l'école, clé des fichiers d'import", example = "ING")
        @NotBlank(message = "Le code est obligatoire.")
        @Size(max = 20, message = "Le code compte au plus 20 caractères.")
        String code,
    @Schema(description = "Libellé du cycle", example = "Cycle Ingénieur")
        @NotBlank(message = "Le libellé est obligatoire.")
        @Size(max = 150, message = "Le libellé compte au plus 150 caractères.")
        String libelle) {}
