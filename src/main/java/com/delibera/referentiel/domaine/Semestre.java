package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/** Semestre d'une année académique ; son rang est unique dans l'année. */
@Entity
@Table(name = "semestre")
public class Semestre extends EntiteEcole {

  public static final String RANG_INVALIDE = "RANG_INVALIDE";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique anneeAcademique;

  @Column(nullable = false, length = 100)
  private String libelle;

  @Column(nullable = false)
  private int rang;

  /** Réservé à JPA. */
  protected Semestre() {}

  public Semestre(AnneeAcademique annee, String libelle, int rang) {
    annee.exigerModifiable();
    if (rang < 1) {
      throw new RegleMetierException(RANG_INVALIDE, "Le rang d'un semestre commence à 1.");
    }
    this.anneeAcademique = annee;
    this.libelle = Objects.requireNonNull(libelle, "libelle");
    this.rang = rang;
  }

  public AnneeAcademique getAnneeAcademique() {
    return anneeAcademique;
  }

  public String getLibelle() {
    return libelle;
  }

  public int getRang() {
    return rang;
  }
}
