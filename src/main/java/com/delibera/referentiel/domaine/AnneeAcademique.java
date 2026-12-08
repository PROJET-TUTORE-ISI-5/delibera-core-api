package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Année académique d'une école, par exemple 2026-2027 (BF01, CU01). Elle comporte des semestres et
 * des sessions d'évaluation, et ouvre des classes et des maquettes.
 *
 * <p>Statut : {@code EN_PREPARATION} → {@code OUVERTE} → {@code CLOTUREE} → {@code ARCHIVEE}.
 * Une année clôturée ou archivée ne change plus : sa maquette reste celle qui a servi.
 */
@Entity
@Table(name = "annee_academique")
public class AnneeAcademique extends EntiteEcole {

  public static final String DATES_INVALIDES = "DATES_INVALIDES";
  public static final String TRANSITION_ANNEE_INVALIDE = "TRANSITION_ANNEE_INVALIDE";
  public static final String ANNEE_NON_MODIFIABLE = "ANNEE_NON_MODIFIABLE";

  @Column(nullable = false, length = 20)
  private String code;

  @Column(name = "date_debut", nullable = false)
  private LocalDate dateDebut;

  @Column(name = "date_fin", nullable = false)
  private LocalDate dateFin;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutAnnee statut;

  /** Réservé à JPA. */
  protected AnneeAcademique() {}

  /** Nouvelle année, en préparation. */
  public AnneeAcademique(String code, LocalDate dateDebut, LocalDate dateFin) {
    this.code = Objects.requireNonNull(code, "code");
    exigerDates(dateDebut, dateFin);
    this.dateDebut = dateDebut;
    this.dateFin = dateFin;
    this.statut = StatutAnnee.EN_PREPARATION;
  }

  /** {@code EN_PREPARATION} → {@code OUVERTE} : les imports (M5) deviennent possibles. */
  public void ouvrir() {
    passer(StatutAnnee.EN_PREPARATION, StatutAnnee.OUVERTE);
  }

  /** {@code OUVERTE} → {@code CLOTUREE}. */
  public void cloturer() {
    passer(StatutAnnee.OUVERTE, StatutAnnee.CLOTUREE);
  }

  /** {@code CLOTUREE} → {@code ARCHIVEE}. */
  public void archiver() {
    passer(StatutAnnee.CLOTUREE, StatutAnnee.ARCHIVEE);
  }

  /** L'année se prépare ou se déroule : ses semestres, classes et maquettes peuvent changer. */
  public boolean estModifiable() {
    return statut == StatutAnnee.EN_PREPARATION || statut == StatutAnnee.OUVERTE;
  }

  /**
   * @throws RegleMetierException {@code ANNEE_NON_MODIFIABLE} si l'année est clôturée ou archivée
   */
  public void exigerModifiable() {
    if (!estModifiable()) {
      throw new RegleMetierException(ANNEE_NON_MODIFIABLE, "L'année " + code + " est "
          + statut.name().toLowerCase().replace('_', ' ') + " : elle ne change plus.");
    }
  }

  private void passer(StatutAnnee attendu, StatutAnnee nouveau) {
    if (statut != attendu) {
      throw new RegleMetierException(TRANSITION_ANNEE_INVALIDE, "L'année " + code
          + " est au statut " + statut + " : elle ne peut pas passer à " + nouveau + ".");
    }
    statut = nouveau;
  }

  static void exigerDates(LocalDate debut, LocalDate fin) {
    Objects.requireNonNull(debut, "dateDebut");
    Objects.requireNonNull(fin, "dateFin");
    if (!debut.isBefore(fin)) {
      throw new RegleMetierException(DATES_INVALIDES,
          "La date de début doit précéder la date de fin.");
    }
  }

  public String getCode() {
    return code;
  }

  public LocalDate getDateDebut() {
    return dateDebut;
  }

  public LocalDate getDateFin() {
    return dateFin;
  }

  public StatutAnnee getStatut() {
    return statut;
  }
}
