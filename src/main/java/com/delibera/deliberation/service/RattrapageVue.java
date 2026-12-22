package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.importation.domaine.StatutNote;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Résultats de rattrapage d'une délibération (CU07, décision 0032) : les notes attendues, déduites
 * de la session normale, et les notes de rattrapage déjà saisies.
 *
 * @param modifiable saisie, confirmation et exclusion possibles : {@code RATTRAPAGE_SAISIR} et
 *     séance pas encore ouverte
 * @param calculDisponible paramètres figés (pré-délibération lancée) : sans eux, les notes
 *     attendues ne se déduisent pas et seules les notes saisies sont listées
 * @param notesApresCalcul notes de rattrapage saisies après la dernière pré-délibération : elle
 *     est à relancer pour les intégrer
 */
@Schema(description = "Résultats de rattrapage d'une délibération")
public record RattrapageVue(
    @Schema(description = "Délibération", example = "12") Long deliberationId,
    @Schema(description = "Statut de la délibération") StatutDeliberation statut,
    @Schema(description = "Saisie possible : RATTRAPAGE_SAISIR, séance pas encore ouverte")
        boolean modifiable,
    @Schema(description = "Pré-délibération lancée : les notes attendues sont déduites")
        boolean calculDisponible,
    @Schema(description = "Date de la dernière pré-délibération (UTC)")
        LocalDateTime datePreDeliberation,
    @Schema(description = "Notes de rattrapage saisies après la dernière pré-délibération",
        example = "6") int notesApresCalcul,
    @Schema(description = "Une ligne par étudiant et par EC") List<Ligne> lignes) {

  /** État d'une ligne. */
  public enum Etat {
    /** Note attendue, pas encore saisie. */
    A_SAISIR,
    /** Note saisie (présent, fraude ou dispense). */
    SAISIE,
    /** Absent, justifié ou non. */
    ABSENTE,
    /** Note sur un EC acquis en session normale, à confirmer ou à exclure. */
    SIGNALEE,
    /** Note signalée, gardée par le gestionnaire. */
    CONFIRMEE
  }

  /** Note attendue ou saisie d'un étudiant pour un EC. */
  @Schema(description = "Note de rattrapage d'un étudiant pour un EC")
  public record Ligne(
      @Schema(description = "Inscription pédagogique", example = "301")
          Long inscriptionPedagogiqueId,
      @Schema(description = "Inscription annuelle", example = "88") Long inscriptionAnnuelleId,
      @Schema(description = "Matricule", example = "ETU-0001") String matricule,
      @Schema(description = "Nom", example = "FICTIF") String nom,
      @Schema(description = "Prénom", example = "Exemple") String prenom,
      @Schema(description = "Code de l'UE", example = "UE11") String codeUE,
      @Schema(description = "Code de l'EC", example = "EC111") String codeEC,
      @Schema(description = "Libellé de l'EC", example = "Analyse 1") String libelleEC,
      @Schema(description = "Note de l'EC en session normale ; nulle si incomplète ou avant "
          + "la pré-délibération", example = "7.00") BigDecimal noteSessionNormale,
      @Schema(description = "EC acquis en session normale (validé ou compensé)")
          boolean acquisSessionNormale,
      @Schema(description = "Note de rattrapage active ; nulle si à saisir", example = "501")
          Long noteId,
      @Schema(description = "Valeur de la note de rattrapage", example = "11.50")
          BigDecimal noteRattrapage,
      @Schema(description = "Statut de la note de rattrapage") StatutNote statut,
      @Schema(description = "Date de la saisie (UTC)") LocalDateTime dateSaisie,
      @Schema(description = "État de la ligne") Etat etat) {}
}
