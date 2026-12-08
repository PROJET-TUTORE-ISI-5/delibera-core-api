package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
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
 * Session d'évaluation d'une année : normale ou rattrapage, une de chaque type au plus
 * (rattachement à M3 validé le 08/12/2026, question ouverte n° 3).
 */
@Entity
@Table(name = "session_evaluation")
public class SessionEvaluation extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique anneeAcademique;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TypeSession type;

  @Column(name = "date_debut", nullable = false)
  private LocalDate dateDebut;

  @Column(name = "date_fin", nullable = false)
  private LocalDate dateFin;

  /** Réservé à JPA. */
  protected SessionEvaluation() {}

  public SessionEvaluation(AnneeAcademique annee, TypeSession type, LocalDate dateDebut,
      LocalDate dateFin) {
    annee.exigerModifiable();
    Objects.requireNonNull(dateDebut, "dateDebut");
    Objects.requireNonNull(dateFin, "dateFin");
    if (dateFin.isBefore(dateDebut)) {
      throw new RegleMetierException(AnneeAcademique.DATES_INVALIDES,
          "La date de fin de la session précède sa date de début.");
    }
    this.anneeAcademique = annee;
    this.type = Objects.requireNonNull(type, "type");
    this.dateDebut = dateDebut;
    this.dateFin = dateFin;
  }

  public AnneeAcademique getAnneeAcademique() {
    return anneeAcademique;
  }

  public TypeSession getType() {
    return type;
  }

  public LocalDate getDateDebut() {
    return dateDebut;
  }

  public LocalDate getDateFin() {
    return dateFin;
  }
}
