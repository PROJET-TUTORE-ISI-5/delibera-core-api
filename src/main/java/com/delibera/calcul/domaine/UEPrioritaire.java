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
 * UE d'une composition minimale qui comblerait le manque de crédits (algorithme A7), pour une
 * décision {@code SOUS_CONDITION} du jury. Rang 1 = l'UE la plus proche de la validation.
 */
@Entity
@Table(name = "ue_prioritaire")
public class UEPrioritaire extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "proposition_decision_id", nullable = false, updatable = false)
  private PropositionDecision proposition;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "resultat_ue_id", nullable = false, updatable = false)
  private ResultatUE resultatUE;

  @Column(name = "credits_apportes", nullable = false, updatable = false)
  private int creditsApportes;

  @Column(nullable = false, precision = 4, scale = 2, updatable = false)
  private BigDecimal ecart;

  @Column(nullable = false, updatable = false)
  private int rang;

  /** Réservé à JPA. */
  protected UEPrioritaire() {}

  /**
   * @param creditsApportes crédits de l'UE encore non acquis
   * @param ecart note de validation moins la moyenne de l'UE (zéro si elle l'atteint déjà)
   */
  public UEPrioritaire(ResultatUE resultatUE, int creditsApportes, BigDecimal ecart, int rang) {
    this.resultatUE = Objects.requireNonNull(resultatUE, "resultatUE");
    this.creditsApportes = creditsApportes;
    this.ecart = Objects.requireNonNull(ecart, "ecart");
    this.rang = rang;
  }

  void rattacherA(PropositionDecision proposition) {
    this.proposition = proposition;
  }

  public ResultatUE getResultatUE() {
    return resultatUE;
  }

  public int getCreditsApportes() {
    return creditsApportes;
  }

  public BigDecimal getEcart() {
    return ecart;
  }

  public int getRang() {
    return rang;
  }
}
