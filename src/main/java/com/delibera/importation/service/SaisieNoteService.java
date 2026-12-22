package com.delibera.importation.service;

import com.delibera.importation.domaine.Note;
import com.delibera.importation.domaine.OrigineNote;
import com.delibera.importation.domaine.StatutNote;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Saisie manuelle d'une note (décision 0009). Une note n'est jamais modifiée : la saisie crée une
 * nouvelle note d'origine {@code SAISIE} et remplace la note active de la même évaluation (BNF04).
 *
 * <p>Permission : {@code NOTE_SAISIR}, ou {@code RATTRAPAGE_SAISIR} pour une évaluation de
 * rattrapage, sur le niveau de l'étudiant (A8).
 */
public interface SaisieNoteService {

  /**
   * Saisit ou corrige une note. Une note identique à la note active (même valeur à l'échelle
   * près, même statut) n'en crée pas de nouvelle (décision 0012) : la note active est rendue.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException inscription pédagogique ou
   *     évaluation inconnues dans l'école
   * @throws com.delibera.commun.erreur.AccesRefuseException permission absente sur le niveau
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_OUVERTE},
   *     {@code NOTE_INCOHERENTE} (évaluation d'un autre enseignement) ou {@code NOTE_INVALIDE}
   */
  @PreAuthorize("hasAnyAuthority('NOTE_SAISIR', 'RATTRAPAGE_SAISIR')")
  NoteSaisie saisir(Long inscriptionPedagogiqueId, Long evaluationId, BigDecimal valeur,
      StatutNote statut);

  /**
   * Saisit ou corrige la note de rattrapage d'une inscription pédagogique : l'évaluation est
   * celle du type « rattrapage » de l'enseignement, dans la session de rattrapage de l'année,
   * créée au besoin avec le libellé du type (comme l'import, décision 0010). Mêmes règles que
   * {@link #saisir}.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException en plus de celles de
   *     {@link #saisir} : {@code RATTRAPAGE_NON_PREVU} (aucun type de rattrapage dans la
   *     maquette), {@code SESSION_ABSENTE} (session de rattrapage non définie)
   */
  @PreAuthorize("hasAuthority('RATTRAPAGE_SAISIR')")
  NoteSaisie saisirRattrapage(Long inscriptionPedagogiqueId, BigDecimal valeur,
      StatutNote statut);

  /**
   * Garde une note de rattrapage active (décision 0032). Journal : {@code NOTE_RAT_CONFIRMEE}.
   *
   * @param deliberationId délibération concernée, pour le journal
   * @throws com.delibera.commun.erreur.RegleMetierException {@code NOTE_NON_RATTRAPAGE} (note
   *     inactive ou d'une autre session), {@code ANNEE_NON_OUVERTE}
   */
  @PreAuthorize("hasAuthority('RATTRAPAGE_SAISIR')")
  void confirmerRattrapage(Long noteId, Long deliberationId);

  /**
   * Exclut une note de rattrapage active : elle est désactivée sans remplaçante et le calcul
   * reprend la session normale (décision 0032). Journal : {@code NOTE_RAT_EXCLUE}.
   *
   * @param deliberationId délibération concernée, pour le journal
   * @throws com.delibera.commun.erreur.RegleMetierException comme {@link #confirmerRattrapage}
   */
  @PreAuthorize("hasAuthority('RATTRAPAGE_SAISIR')")
  void exclureRattrapage(Long noteId, Long deliberationId);

  /** Note saisie, ou note active inchangée. */
  @Schema(description = "Note saisie ou note active inchangée")
  record NoteSaisie(
      @Schema(description = "Identifiant de la note", example = "501") Long id,
      @Schema(description = "Inscription pédagogique", example = "301")
          Long inscriptionPedagogiqueId,
      @Schema(description = "Évaluation", example = "41") Long evaluationId,
      @Schema(description = "Valeur, sur 20 ; absente si le statut n'est pas PRESENT",
          example = "14.50") BigDecimal valeur,
      @Schema(description = "Statut de la note") StatutNote statut,
      @Schema(description = "Origine de la note") OrigineNote origine,
      @Schema(description = "Date de la saisie") LocalDateTime dateSaisie,
      @Schema(description = "Note remplacée, si la saisie corrige une note", example = "500")
          Long noteRemplaceeId,
      @Schema(description = "Faux si la note saisie était identique à la note active")
          boolean creee) {

    static NoteSaisie de(Note note, boolean creee) {
      return new NoteSaisie(note.getId(), note.getInscriptionPedagogique().getId(),
          note.getEvaluation().getId(), note.getValeur(), note.getStatut(), note.getOrigine(),
          note.getDateSaisie(),
          note.getNoteRemplacee() == null ? null : note.getNoteRemplacee().getId(), creee);
    }
  }
}
