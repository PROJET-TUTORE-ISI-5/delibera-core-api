package com.delibera.deliberation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.securite.domaine.QualiteJury;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Personne désignée dans le jury d'une délibération (CU17), avec sa qualité : ses droits de jury
 * ne valent que pour cette délibération (A8). Elle désigne un compte de l'école (M1), par son
 * identifiant.
 */
@Entity
@Table(name = "membre_jury")
public class MembreJury extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "deliberation_id", nullable = false, updatable = false)
  private Deliberation deliberation;

  @Column(name = "utilisateur_id", nullable = false, updatable = false)
  private Long utilisateurId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private QualiteJury qualite;

  @Column(name = "date_designation", nullable = false)
  private LocalDate dateDesignation;

  /** Réservé à JPA. */
  protected MembreJury() {}

  MembreJury(Deliberation deliberation, Long utilisateurId, QualiteJury qualite,
      LocalDate dateDesignation) {
    this.deliberation = Objects.requireNonNull(deliberation, "deliberation");
    this.utilisateurId = Objects.requireNonNull(utilisateurId, "utilisateurId");
    this.qualite = Objects.requireNonNull(qualite, "qualite");
    this.dateDesignation = Objects.requireNonNull(dateDesignation, "dateDesignation");
  }

  /** Change de qualité (président ↔ membre) : c'est une nouvelle désignation. */
  void requalifier(QualiteJury nouvelle, LocalDate date) {
    if (qualite != nouvelle) {
      this.qualite = nouvelle;
      this.dateDesignation = date;
    }
  }

  public boolean estPresident() {
    return qualite == QualiteJury.PRESIDENT;
  }

  public Deliberation getDeliberation() {
    return deliberation;
  }

  public Long getUtilisateurId() {
    return utilisateurId;
  }

  public QualiteJury getQualite() {
    return qualite;
  }

  public LocalDate getDateDesignation() {
    return dateDesignation;
  }
}
