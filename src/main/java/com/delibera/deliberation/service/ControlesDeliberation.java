package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.StatutDeliberation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * « Prêt à clôturer ? » (décision 0046) : les contrôles de la prochaine étape d'une
 * délibération. Un contrôle bloquant non satisfait empêche l'étape ; un avertissement la laisse
 * passer.
 */
@Schema(description = "Contrôles de la prochaine étape d'une délibération (décision 0046)")
public record ControlesDeliberation(
    @Schema(description = "Délibération", example = "12") Long deliberationId,
    @Schema(description = "Statut de la délibération") StatutDeliberation statut,
    @Schema(description = "Prochaine étape ; absente une fois les résultats publiés")
    Etape etape,
    @Schema(description = "Aucun contrôle bloquant non satisfait : l'étape est possible")
    boolean pret,
    @Schema(description = "Contrôles de l'étape, bloquants d'abord") List<Controle> controles) {

  /** Étapes contrôlées. */
  public enum Etape {
    /** Ouverture de la séance (depuis la pré-délibération). */
    OUVERTURE_SEANCE,
    /** Validation : clôture de la délibération. */
    CLOTURE,
    /** Publication des résultats. */
    PUBLICATION
  }

  /** Gravité d'un contrôle. */
  public enum Gravite {
    /** Empêche l'étape tant qu'il n'est pas satisfait. */
    BLOQUANT,
    /** Signale un point à vérifier, sans empêcher l'étape. */
    AVERTISSEMENT
  }

  /** Un contrôle et son résultat. */
  @Schema(description = "Un contrôle de l'étape")
  public record Controle(
      @Schema(description = "Code du contrôle, qui est aussi le code d'erreur du refus",
          example = "NOTES_SIGNALEES") String code,
      @Schema(description = "Gravité") Gravite gravite,
      @Schema(description = "Satisfait : rien à faire") boolean satisfait,
      @Schema(description = "Éléments en cause (0 si satisfait)", example = "2") int nombre,
      @Schema(description = "Explication en français") String message) {}
}
