package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Niveau;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * EC dû par un étudiant (BF08) : ses crédits, son niveau et son année d'origine. Il est repris
 * l'année suivante par une inscription pédagogique de motif {@code DETTE}, qui désigne la dette
 * de la situation en vigueur à la clôture de la délibération (décision 0017). Chaque situation
 * constate ses propres dettes : une dette antérieure toujours due y est reportée.
 */
@Entity
@Table(name = "dette")
public class Dette extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "situation_academique_id", nullable = false, updatable = false)
  private SituationAcademique situation;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ec_id", nullable = false, updatable = false)
  private EC ec;

  @Column(nullable = false, updatable = false)
  private int credits;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "niveau_origine_id", nullable = false, updatable = false)
  private Niveau niveauOrigine;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_origine_id", nullable = false, updatable = false)
  private AnneeAcademique anneeOrigine;

  /** Réservé à JPA. */
  protected Dette() {}

  public Dette(EC ec, int credits, Niveau niveauOrigine, AnneeAcademique anneeOrigine) {
    this.ec = Objects.requireNonNull(ec, "ec");
    this.credits = credits;
    this.niveauOrigine = Objects.requireNonNull(niveauOrigine, "niveauOrigine");
    this.anneeOrigine = Objects.requireNonNull(anneeOrigine, "anneeOrigine");
  }

  /** Copie pour une nouvelle situation : la dette est toujours due (A4). */
  public Dette reporter() {
    return new Dette(ec, credits, niveauOrigine, anneeOrigine);
  }

  /** Même EC, mêmes crédits, même origine. */
  public boolean memeDette(Dette autre) {
    return Objects.equals(ec.getId(), autre.ec.getId()) && credits == autre.credits
        && Objects.equals(niveauOrigine.getId(), autre.niveauOrigine.getId())
        && Objects.equals(anneeOrigine.getId(), autre.anneeOrigine.getId());
  }

  void rattacherA(SituationAcademique situation) {
    this.situation = situation;
  }

  public SituationAcademique getSituation() {
    return situation;
  }

  public EC getEc() {
    return ec;
  }

  public int getCredits() {
    return credits;
  }

  public Niveau getNiveauOrigine() {
    return niveauOrigine;
  }

  public AnneeAcademique getAnneeOrigine() {
    return anneeOrigine;
  }
}
