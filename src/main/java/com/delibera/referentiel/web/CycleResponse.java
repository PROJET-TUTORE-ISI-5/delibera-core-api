package com.delibera.referentiel.web;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cycle de l'école")
record CycleResponse(
    @Schema(description = "Identifiant technique", example = "51") Long id,
    @Schema(description = "Code unique dans l'école", example = "ING") String code,
    @Schema(description = "Libellé du cycle", example = "Cycle Ingénieur") String libelle) {}
