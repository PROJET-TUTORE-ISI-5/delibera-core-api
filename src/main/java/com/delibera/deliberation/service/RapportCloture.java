package com.delibera.deliberation.service;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/** Résultat de la validation d'une délibération (CU08). */
@Schema(description = "Résultat de la validation")
public record RapportCloture(
    Long deliberationId,
    LocalDateTime dateCloture,
    @Schema(description = "Synthèse au moment de la clôture") SyntheseDeliberation synthese,
    @Schema(description = "Acquis enregistrés (origine DELIBERATION)") int acquisEnregistres,
    @Schema(description = "EC déjà acquis par l'étudiant, non enregistrés à nouveau")
        int acquisExistants) {}
