package com.delibera.deliberation.service;

import io.swagger.v3.oas.annotations.media.Schema;

/** Compte actif de l'école, désignable dans un jury (CU17, décision 0030). */
@Schema(description = "Compte actif de l'école, désignable dans un jury")
public record CompteDesignable(
    @Schema(example = "12") Long id,
    @Schema(example = "Paule Exemple") String nomComplet,
    @Schema(example = "paule.exemple@ecole.test") String email) {}
