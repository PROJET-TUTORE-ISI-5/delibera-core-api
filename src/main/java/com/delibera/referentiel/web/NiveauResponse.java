package com.delibera.referentiel.web;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Niveau de l'école, avec son cycle et son niveau suivant")
record NiveauResponse(
    @Schema(description = "Identifiant technique", example = "151") Long id,
    @Schema(description = "Code unique dans l'école", example = "ING3") String code,
    @Schema(description = "Numéro du niveau dans son cycle", example = "3") int numero,
    @Schema(description = "Libellé du niveau", example = "Ing 3") String libelle,
    @Schema(description = "Le niveau délivre un diplôme", example = "false") boolean diplomant,
    @Schema(description = "Identifiant du cycle", example = "51") Long cycleId,
    @Schema(description = "Code du cycle", example = "ING") String cycleCode,
    @Schema(description = "Libellé du cycle", example = "Cycle Ingénieur") String cycleLibelle,
    @Schema(description = "Identifiant du niveau suivant ; absent pour une sortie de parcours",
        example = "152", nullable = true)
        Long niveauSuivantId,
    @Schema(description = "Code du niveau suivant", example = "ING4", nullable = true)
        String niveauSuivantCode) {}
