package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.EC;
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
 * EC acquis par un étudiant, au titre d'une année (SPEC M5, section 6). Un EC n'est crédité
 * qu'une fois par étudiant (T10, contrainte en base). Un acquis n'est jamais modifié.
 */
@Entity
@Table(name = "acquis_ec")
public class AcquisEC extends EntiteEcole {

  public static final String CREDITS_INVALIDES = "CREDITS_INVALIDES";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "etudiant_id", nullable = false, updatable = false)
  private Etudiant etudiant;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ec_id", nullable = false, updatable = false)
  private EC ec;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique anneeAcademique;

  @Column(nullable = false, updatable = false)
  private int credits;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20, updatable = false)
  private OrigineAcquis origine;

  @Column(name = "date_acquisition", nullable = false, updatable = false)
  private LocalDate dateAcquisition;

  /** Import qui a créé l'acquis ; nul pour un acquis accordé par une délibération. */
  @Column(name = "import_fichier_id", updatable = false)
  private Long importId;

  protected AcquisEC() {}

  /**
   * @throws RegleMetierException {@code CREDITS_INVALIDES} si les crédits ne sont pas positifs
   */
  public AcquisEC(Etudiant etudiant, EC ec, AnneeAcademique anneeAcademique, int credits,
      OrigineAcquis origine, LocalDate dateAcquisition, Long importId) {
    if (credits <= 0) {
      throw new RegleMetierException(CREDITS_INVALIDES, "Les crédits acquis pour l'EC "
          + ec.getCodeEC() + " doivent être positifs.");
    }
    this.etudiant = Objects.requireNonNull(etudiant, "etudiant");
    this.ec = Objects.requireNonNull(ec, "ec");
    this.anneeAcademique = Objects.requireNonNull(anneeAcademique, "anneeAcademique");
    this.credits = credits;
    this.origine = Objects.requireNonNull(origine, "origine");
    this.dateAcquisition = Objects.requireNonNull(dateAcquisition, "dateAcquisition");
    this.importId = importId;
  }

  public Etudiant getEtudiant() {
    return etudiant;
  }

  public EC getEc() {
    return ec;
  }

  public AnneeAcademique getAnneeAcademique() {
    return anneeAcademique;
  }

  public int getCredits() {
    return credits;
  }

  public OrigineAcquis getOrigine() {
    return origine;
  }

  public LocalDate getDateAcquisition() {
    return dateAcquisition;
  }

  public Long getImportId() {
    return importId;
  }
}
