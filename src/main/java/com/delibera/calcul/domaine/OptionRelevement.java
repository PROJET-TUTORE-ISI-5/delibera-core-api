package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Relèvement d'une seule note d'EC qui suffit à satisfaire la condition dérogée (algorithme A6).
 * Le jury l'applique ou non (M7) ; rang 1 = le moins de points ajoutés.
 */
@Entity
@Table(name = "option_relevement")
public class OptionRelevement extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "proposition_decision_id", nullable = false, updatable = false)
  private PropositionDecision proposition;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "resultat_ec_id", nullable = false, updatable = false)
  private ResultatEC resultatEC;

  @Column(name = "note_actuelle", nullable = false, precision = 4, scale = 2, updatable = false)
  private BigDecimal noteActuelle;

  @Column(name = "note_cible", nullable = false, precision = 4, scale = 2, updatable = false)
  private BigDecimal noteCible;

  @Column(name = "points_ajoutes", nullable = false, precision = 4, scale = 2,
      updatable = false)
  private BigDecimal pointsAjoutes;

  @Column(name = "credits_obtenus", nullable = false, updatable = false)
  private int creditsObtenus;

  @Column(nullable = false)
  private int rang;

  /** Réservé à JPA. */
  protected OptionRelevement() {}

  /**
   * @param noteActuelle note retenue avant relèvement
   * @param noteCible note de validation, ou note éliminatoire pour seulement lever l'élimination
   * @param creditsObtenus valeur de la variable de la condition après relèvement
   */
  public OptionRelevement(ResultatEC resultatEC, BigDecimal noteActuelle, BigDecimal noteCible,
      int creditsObtenus) {
    this.resultatEC = Objects.requireNonNull(resultatEC, "resultatEC");
    this.noteActuelle = Objects.requireNonNull(noteActuelle, "noteActuelle");
    this.noteCible = Objects.requireNonNull(noteCible, "noteCible");
    this.pointsAjoutes = noteCible.subtract(noteActuelle);
    this.creditsObtenus = creditsObtenus;
  }

  void classer(int rang) {
    this.rang = rang;
  }

  void rattacherA(PropositionDecision proposition) {
    this.proposition = proposition;
  }

  public ResultatEC getResultatEC() {
    return resultatEC;
  }

  public BigDecimal getNoteActuelle() {
    return noteActuelle;
  }

  public BigDecimal getNoteCible() {
    return noteCible;
  }

  public BigDecimal getPointsAjoutes() {
    return pointsAjoutes;
  }

  public int getCreditsObtenus() {
    return creditsObtenus;
  }

  public int getRang() {
    return rang;
  }
}
