package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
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
 * Inscription d'un étudiant pour une année (SPEC M5, section 6) : elle le place dans un niveau et
 * une filière, éventuellement une spécialité et une classe. Une seule par étudiant et par année
 * (contrainte en base) ; elle définit la population de chaque délibération.
 */
@Entity
@Table(name = "inscription_annuelle")
public class InscriptionAnnuelle extends EntiteEcole {

  public static final String FILIERE_NE_COUVRE_PAS_NIVEAU = "FILIERE_NE_COUVRE_PAS_NIVEAU";
  public static final String SPECIALITE_HORS_FILIERE = "SPECIALITE_HORS_FILIERE";
  public static final String CLASSE_INCOHERENTE = "CLASSE_INCOHERENTE";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "etudiant_id", nullable = false, updatable = false)
  private Etudiant etudiant;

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

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "classe_id")
  private Classe classe;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutInscription statut;

  @Column(name = "date_inscription")
  private LocalDate dateInscription;

  /** Import qui a créé l'inscription ; nul pour une donnée saisie à la main. */
  @Column(name = "import_fichier_id", updatable = false)
  private Long importId;

  protected InscriptionAnnuelle() {}

  /**
   * @throws RegleMetierException voir {@link #verifier}
   */
  public InscriptionAnnuelle(Etudiant etudiant, AnneeAcademique annee, Placement placement,
      StatutInscription statut, LocalDate dateInscription, Long importId) {
    verifier(annee, placement);
    this.etudiant = Objects.requireNonNull(etudiant, "etudiant");
    this.anneeAcademique = annee;
    this.niveau = placement.niveau();
    this.filiere = placement.filiere();
    this.specialite = placement.specialite();
    this.classe = placement.classe();
    this.statut = Objects.requireNonNull(statut, "statut");
    this.dateInscription = dateInscription;
    this.importId = importId;
  }

  /**
   * Invariants de l'inscription (SPEC M5, section 7 ; OCL de l'analyse) : la filière couvre le
   * niveau, la spécialité appartient à la filière, et la classe éventuelle est de la même année,
   * du même niveau, de la même filière et de la même spécialité.
   *
   * @throws RegleMetierException {@code FILIERE_NE_COUVRE_PAS_NIVEAU},
   *     {@code SPECIALITE_HORS_FILIERE} ou {@code CLASSE_INCOHERENTE}
   */
  public static void verifier(AnneeAcademique annee, Placement placement) {
    Objects.requireNonNull(annee, "annee");
    Objects.requireNonNull(placement, "placement");
    Niveau niveau = placement.niveau();
    Filiere filiere = placement.filiere();
    if (!filiere.couvre(niveau)) {
      throw new RegleMetierException(FILIERE_NE_COUVRE_PAS_NIVEAU, "La filière "
          + filiere.getCode() + " ne couvre pas le niveau " + niveau.getCode() + ".");
    }
    Specialite specialite = placement.specialite();
    if (specialite != null && !memeId(specialite.getFiliere().getId(), filiere.getId())) {
      throw new RegleMetierException(SPECIALITE_HORS_FILIERE, "La spécialité "
          + specialite.getCode() + " n'appartient pas à la filière " + filiere.getCode() + ".");
    }
    Classe classe = placement.classe();
    if (classe != null && !(memeId(classe.getAnneeAcademique().getId(), annee.getId())
        && memeId(classe.getNiveau().getId(), niveau.getId())
        && memeId(classe.getFiliere().getId(), filiere.getId())
        && memeId(idDe(classe.getSpecialite()), idDe(specialite)))) {
      throw new RegleMetierException(CLASSE_INCOHERENTE, "La classe " + classe.getLibelle()
          + " ne correspond pas à l'année, au niveau, à la filière ou à la spécialité.");
    }
  }

  private static boolean memeId(Long a, Long b) {
    return Objects.equals(a, b);
  }

  private static Long idDe(Specialite specialite) {
    return specialite == null ? null : specialite.getId();
  }

  public Etudiant getEtudiant() {
    return etudiant;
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

  public Classe getClasse() {
    return classe;
  }

  public StatutInscription getStatut() {
    return statut;
  }

  public LocalDate getDateInscription() {
    return dateInscription;
  }

  public Long getImportId() {
    return importId;
  }

  /** Place de l'étudiant dans l'année : niveau et filière, spécialité et classe facultatives. */
  public record Placement(Niveau niveau, Filiere filiere, Specialite specialite, Classe classe) {

    public Placement {
      Objects.requireNonNull(niveau, "niveau");
      Objects.requireNonNull(filiere, "filiere");
    }
  }
}
