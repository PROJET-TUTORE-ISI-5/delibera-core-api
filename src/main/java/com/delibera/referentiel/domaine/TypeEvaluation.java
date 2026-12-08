package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Type d'évaluation prévu pour un enseignement : nature, libellé et poids dans la note de l'EC
 * (rattachement à M3 validé le 08/12/2026). Créé et modifié par sa {@link MaquetteUE}.
 */
@Entity
@Table(name = "type_evaluation")
public class TypeEvaluation extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "enseignement_id", nullable = false, updatable = false)
  private Enseignement enseignement;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private NatureEvaluation nature;

  @Column(nullable = false, length = 100)
  private String libelle;

  @Column(nullable = false, precision = 5, scale = 2)
  private BigDecimal pourcentage;

  /** Réservé à JPA. */
  protected TypeEvaluation() {}

  TypeEvaluation(Enseignement enseignement, String libelle) {
    this.enseignement = enseignement;
    this.libelle = libelle;
  }

  void definir(NatureEvaluation nature, BigDecimal pourcentage) {
    this.nature = Objects.requireNonNull(nature, "nature");
    this.pourcentage = Objects.requireNonNull(pourcentage, "pourcentage");
  }

  /** Évaluation de la session de rattrapage. */
  public boolean estRattrapage() {
    return nature == NatureEvaluation.RAT;
  }

  public Enseignement getEnseignement() {
    return enseignement;
  }

  public NatureEvaluation getNature() {
    return nature;
  }

  public String getLibelle() {
    return libelle;
  }

  public BigDecimal getPourcentage() {
    return pourcentage;
  }
}
