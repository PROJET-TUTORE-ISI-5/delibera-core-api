package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.Evaluation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Note d'un étudiant à une évaluation (SPEC M5, section 6). Une note n'est jamais modifiée ni
 * supprimée (BNF04) : une correction crée une nouvelle note, qui désigne l'ancienne, devenue
 * inactive ({@link #remplacerPar}). Une seule note active par inscription et par évaluation.
 */
@Entity
@Table(name = "note")
public class Note extends EntiteEcole {

  public static final BigDecimal NOTE_MAXIMALE = new BigDecimal("20");
  public static final int DECIMALES = 2;
  public static final String NOTE_INVALIDE = "NOTE_INVALIDE";
  public static final String NOTE_INCOHERENTE = "NOTE_INCOHERENTE";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_pedagogique_id", nullable = false, updatable = false)
  private InscriptionPedagogique inscriptionPedagogique;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "evaluation_id", nullable = false, updatable = false)
  private Evaluation evaluation;

  @Column(precision = 4, scale = DECIMALES, updatable = false)
  private BigDecimal valeur;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20, updatable = false)
  private StatutNote statut;

  @Column(name = "date_saisie", nullable = false, updatable = false)
  private LocalDateTime dateSaisie;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10, updatable = false)
  private OrigineNote origine;

  @Column(nullable = false)
  private boolean active;

  /** Note que celle-ci remplace, inactive ; nulle pour une première note. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "note_remplacee_id", updatable = false)
  private Note noteRemplacee;

  /**
   * Note de rattrapage sur un EC acquis en session normale, gardée par le gestionnaire
   * (décision 0032).
   */
  @Column(name = "rattrapage_confirme", nullable = false)
  private boolean rattrapageConfirme;

  /** Import qui a créé la note ; nul pour une saisie manuelle. */
  @Column(name = "import_fichier_id", updatable = false)
  private Long importId;

  protected Note() {}

  /**
   * Note active, pas encore reliée à une note qu'elle remplacerait.
   *
   * @throws RegleMetierException voir {@link #verifier}
   */
  public Note(InscriptionPedagogique inscription, Evaluation evaluation, BigDecimal valeur,
      StatutNote statut, OrigineNote origine, LocalDateTime dateSaisie, Long importId) {
    verifier(inscription, evaluation, valeur, statut);
    this.inscriptionPedagogique = inscription;
    this.evaluation = evaluation;
    this.valeur = valeur;
    this.statut = statut;
    this.origine = Objects.requireNonNull(origine, "origine");
    this.dateSaisie = Objects.requireNonNull(dateSaisie, "dateSaisie");
    this.importId = importId;
    this.active = true;
  }

  /**
   * Règles d'une note (SPEC M5, sections 6 et 7) : l'évaluation porte sur l'enseignement de
   * l'inscription ; valeur entre 0 et 20, deux décimales au plus, présente si et seulement si
   * l'étudiant était présent.
   *
   * @throws RegleMetierException {@code NOTE_INCOHERENTE}, {@code NOTE_INVALIDE}
   */
  public static void verifier(InscriptionPedagogique inscription, Evaluation evaluation,
      BigDecimal valeur, StatutNote statut) {
    Objects.requireNonNull(inscription, "inscriptionPedagogique");
    Objects.requireNonNull(evaluation, "evaluation");
    Objects.requireNonNull(statut, "statut");
    if (!Objects.equals(evaluation.getTypeEvaluation().getEnseignement().getId(),
        inscription.getEnseignement().getId())) {
      throw new RegleMetierException(NOTE_INCOHERENTE,
          "L'évaluation ne porte pas sur l'enseignement de l'inscription.");
    }
    valeurInvalide(valeur, statut).ifPresent(message -> {
      throw new RegleMetierException(NOTE_INVALIDE, message);
    });
  }

  /** Raison pour laquelle la valeur ne convient pas au statut, vide si elle convient. */
  public static Optional<String> valeurInvalide(BigDecimal valeur, StatutNote statut) {
    if (statut != StatutNote.PRESENT) {
      return valeur == null ? Optional.empty()
          : Optional.of("Une note " + statut + " n'a pas de valeur.");
    }
    if (valeur == null) {
      return Optional.of("Un étudiant présent doit avoir une note.");
    }
    if (valeur.signum() < 0 || valeur.compareTo(NOTE_MAXIMALE) > 0
        || valeur.stripTrailingZeros().scale() > DECIMALES) {
      return Optional.of("La note " + valeur.toPlainString()
          + " doit être comprise entre 0 et 20, avec deux décimales au plus.");
    }
    return Optional.empty();
  }

  /** Même valeur (à l'échelle près) et même statut que cette note. */
  public boolean memeResultat(BigDecimal autreValeur, StatutNote autreStatut) {
    boolean memeValeur = valeur == null ? autreValeur == null
        : autreValeur != null && valeur.compareTo(autreValeur) == 0;
    return memeValeur && statut == autreStatut;
  }

  /**
   * Remplace cette note active par une nouvelle note de la même inscription et de la même
   * évaluation : celle-ci devient inactive, la nouvelle la désigne. Rien d'autre ne change.
   *
   * @throws IllegalStateException note déjà inactive, ou nouvelle note d'une autre inscription
   *     ou d'une autre évaluation
   */
  public void remplacerPar(Note nouvelle) {
    // Comparaison par identifiant : une note chargée peut tenir des proxys Hibernate.
    if (!active || nouvelle.noteRemplacee != null
        || !Objects.equals(nouvelle.inscriptionPedagogique.getId(),
            inscriptionPedagogique.getId())
        || !Objects.equals(nouvelle.evaluation.getId(), evaluation.getId())) {
      throw new IllegalStateException("Remplacement de note incohérent.");
    }
    this.active = false;
    nouvelle.noteRemplacee = this;
  }

  /**
   * Garde une note de rattrapage signalée (décision 0032).
   *
   * @throws IllegalStateException note inactive
   */
  public void confirmerRattrapage() {
    if (!active) {
      throw new IllegalStateException("Note inactive : rien à confirmer.");
    }
    this.rattrapageConfirme = true;
  }

  /**
   * Écarte une note active sans la remplacer : elle ne compte plus au calcul (décision 0032).
   *
   * @throws IllegalStateException note déjà inactive
   */
  public void exclure() {
    if (!active) {
      throw new IllegalStateException("Note déjà inactive.");
    }
    this.active = false;
  }

  public boolean isRattrapageConfirme() {
    return rattrapageConfirme;
  }

  public InscriptionPedagogique getInscriptionPedagogique() {
    return inscriptionPedagogique;
  }

  public Evaluation getEvaluation() {
    return evaluation;
  }

  public BigDecimal getValeur() {
    return valeur;
  }

  public StatutNote getStatut() {
    return statut;
  }

  public LocalDateTime getDateSaisie() {
    return dateSaisie;
  }

  public OrigineNote getOrigine() {
    return origine;
  }

  public boolean isActive() {
    return active;
  }

  public Note getNoteRemplacee() {
    return noteRemplacee;
  }

  public Long getImportId() {
    return importId;
  }
}
