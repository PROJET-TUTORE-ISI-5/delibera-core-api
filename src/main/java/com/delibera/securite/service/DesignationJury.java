package com.delibera.securite.service;

import com.delibera.securite.domaine.QualiteJury;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Désignation d'un utilisateur dans le jury d'une délibération, pour « Mon compte » et les droits
 * de jury côté client (A8).
 */
@Schema(description = "Jury où l'utilisateur est désigné")
public record DesignationJury(
    @Schema(description = "Délibération", example = "12") Long deliberationId,
    QualiteJury qualite,
    @Schema(description = "Code de l'année", example = "2026-2027") String annee,
    @Schema(description = "Code du niveau", example = "ING1") String niveau,
    @Schema(description = "Statut de la délibération", example = "EN_SEANCE") String statut) {}
