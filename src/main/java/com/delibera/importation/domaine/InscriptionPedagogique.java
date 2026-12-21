package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Inscription d'un étudiant à un enseignement de la maquette de son année (SPEC M5, section 6).
 * Au plus une par inscription annuelle et par enseignement (contrainte en base).
 */
@Entity
@Table(name = "inscription_pedagogique")
public class InscriptionPedagogique extends EntiteEcole {

  public static final String ENSEIGNEMENT_INCOHERENT = "ENSEIGNEMENT_INCOHERENT";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_annuelle_id", nullable = false, updatable = false)
  private InscriptionAnnuelle inscriptionAnnuelle;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "enseignement_id", nullable = false, updatable = false)
  private Enseignement enseignement;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private MotifInscriptionEC motif;

  /**
   * Dette reprise (M6), pour le motif {@code DETTE} : rattachée à l'import, ou à la
   * pré-délibération si la dette est connue plus tard ; nulle pour une dette d'avant Delibera
   * (décisions 0017, 0024).
   */
  @Column(name = "dette_id")
  private Long detteId;

  /** Import qui a créé l'inscription ; nul pour une donnée saisie à la main. */
  @Column(name = "import_fichier_id", updatable = false)
  private Long importId;

  protected InscriptionPedagogique() {}

  /**
   * @throws RegleMetierException voir {@link #verifier}
   */
  public InscriptionPedagogique(InscriptionAnnuelle inscriptionAnnuelle,
      Enseignement enseignement, MotifInscriptionEC motif, Long importId) {
    verifier(inscriptionAnnuelle, enseignement, motif);
    this.inscriptionAnnuelle = inscriptionAnnuelle;
    this.enseignement = enseignement;
    this.motif = motif;
    this.importId = importId;
  }

  /**
   * Invariant {@code inscriptionCoherente} (SPEC M5, section 7) : l'enseignement appartient à la
   * maquette de la même année ; pour le motif {@code NORMAL}, à une UE du niveau de l'étudiant,
   * ouverte à sa filière et à sa spécialité ; pour le motif {@code DETTE}, à une UE d'un niveau
   * antérieur du même cycle. Le lien à la dette n'est pas contrôlé tant que M6 n'existe pas
   * (décision 0010).
   *
   * @throws RegleMetierException {@code ENSEIGNEMENT_INCOHERENT}
   */
  public static void verifier(InscriptionAnnuelle inscription, Enseignement enseignement,
      MotifInscriptionEC motif) {
    Objects.requireNonNull(inscription, "inscriptionAnnuelle");
    Objects.requireNonNull(enseignement, "enseignement");
    Objects.requireNonNull(motif, "motif");
    MaquetteUE maquette = enseignement.getMaquetteUE();
    boolean memeAnnee = Objects.equals(maquette.getSemestre().getAnneeAcademique().getId(),
        inscription.getAnneeAcademique().getId());
    boolean coherent = motif == MotifInscriptionEC.NORMAL
        ? suitNormalement(inscription, maquette)
        : niveauAnterieur(maquette.getNiveau(), inscription.getNiveau());
    if (!memeAnnee || !coherent) {
      throw new RegleMetierException(ENSEIGNEMENT_INCOHERENT, "L'enseignement "
          + enseignement.getEc().getCodeEC() + " n'est pas ouvert à l'inscription "
          + motif.name().toLowerCase() + " de l'étudiant "
          + inscription.getEtudiant().getMatricule() + ".");
    }
  }

  /** Enseignement du niveau de l'étudiant, ouvert à sa filière et à sa spécialité. */
  public static boolean suitNormalement(InscriptionAnnuelle inscription, MaquetteUE maquette) {
    return Objects.equals(maquette.getNiveau().getId(), inscription.getNiveau().getId())
        && maquette.estOuverteA(inscription.getFiliere(), inscription.getSpecialite());
  }

  /** Niveau du même cycle et de numéro inférieur : celui d'une dette. */
  public static boolean niveauAnterieur(Niveau niveau, Niveau niveauEtudiant) {
    return Objects.equals(niveau.getCycle().getId(), niveauEtudiant.getCycle().getId())
        && niveau.getNumero() < niveauEtudiant.getNumero();
  }

  public InscriptionAnnuelle getInscriptionAnnuelle() {
    return inscriptionAnnuelle;
  }

  public Enseignement getEnseignement() {
    return enseignement;
  }

  public MotifInscriptionEC getMotif() {
    return motif;
  }

  /**
   * Rattache cette reprise à sa dette (décision 0024).
   *
   * @throws IllegalStateException motif {@code NORMAL}, ou déjà rattachée à une autre dette
   */
  public void rattacherDette(Long dette) {
    if (motif != MotifInscriptionEC.DETTE
        || (detteId != null && !detteId.equals(dette))) {
      throw new IllegalStateException("Rattachement de dette incohérent.");
    }
    this.detteId = Objects.requireNonNull(dette, "dette");
  }

  public Long getDetteId() {
    return detteId;
  }

  public Long getImportId() {
    return importId;
  }
}
