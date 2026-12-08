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

/**
 * Classe d'une année : un niveau, une filière qui couvre ce niveau et, éventuellement, une
 * spécialité de cette filière (OCL Classe).
 */
@Entity
@Table(name = "classe")
public class Classe extends EntiteEcole {

  public static final String FILIERE_NE_COUVRE_PAS_NIVEAU = "FILIERE_NE_COUVRE_PAS_NIVEAU";
  public static final String SPECIALITE_HORS_FILIERE = "SPECIALITE_HORS_FILIERE";

  @Column(nullable = false, length = 150)
  private String libelle;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique anneeAcademique;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "niveau_id", nullable = false)
  private Niveau niveau;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "filiere_id", nullable = false)
  private Filiere filiere;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "specialite_id")
  private Specialite specialite;

  /** Réservé à JPA. */
  protected Classe() {}

  public Classe(AnneeAcademique annee, String libelle, Niveau niveau, Filiere filiere,
      Specialite specialite) {
    this.anneeAcademique = Objects.requireNonNull(annee, "annee");
    modifier(libelle, niveau, filiere, specialite);
  }

  /**
   * Remplace le libellé, le niveau, la filière et la spécialité ; l'année ne change pas.
   *
   * @throws RegleMetierException {@code ANNEE_NON_MODIFIABLE}, {@code FILIERE_NE_COUVRE_PAS_NIVEAU}
   *     ou {@code SPECIALITE_HORS_FILIERE}
   */
  public void modifier(String libelle, Niveau niveau, Filiere filiere, Specialite specialite) {
    anneeAcademique.exigerModifiable();
    Objects.requireNonNull(niveau, "niveau");
    Objects.requireNonNull(filiere, "filiere");
    if (!filiere.couvre(niveau)) {
      throw new RegleMetierException(FILIERE_NE_COUVRE_PAS_NIVEAU, "La filière "
          + filiere.getCode() + " ne couvre pas le niveau " + niveau.getCode() + ".");
    }
    if (specialite != null
        && !Entites.meme(specialite.getFiliere(), filiere)) {
      throw new RegleMetierException(SPECIALITE_HORS_FILIERE, "La spécialité "
          + specialite.getCode() + " n'appartient pas à la filière " + filiere.getCode() + ".");
    }
    this.libelle = Objects.requireNonNull(libelle, "libelle");
    this.niveau = niveau;
    this.filiere = filiere;
    this.specialite = specialite;
  }

  public String getLibelle() {
    return libelle;
  }

  public AnneeAcademique getAnneeAcademique() {
    return anneeAcademique;
  }

  public Niveau getNiveau() {
    return niveau;
  }

  public Filiere getFiliere() {
    return filiere;
  }

  public Specialite getSpecialite() {
    return specialite;
  }
}
