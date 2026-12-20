package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.Reglages;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Note d'un EC pour une inscription pédagogique (algorithme A3). La note calculée n'est jamais
 * modifiée : une note relevée par le jury la double ({@link #noteRetenue()}).
 */
@Entity
@Table(name = "resultat_ec")
public class ResultatEC extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "resultat_ue_id", nullable = false, updatable = false)
  private ResultatUE resultatUE;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_pedagogique_id", nullable = false, updatable = false)
  private InscriptionPedagogique inscriptionPedagogique;

  @Column(name = "note_ec", precision = 4, scale = 2, updatable = false)
  private BigDecimal noteEC;

  @Column(name = "note_relevee", precision = 4, scale = 2, updatable = false)
  private BigDecimal noteRelevee;

  @Column(nullable = false, updatable = false)
  private boolean valide;

  @Column(nullable = false, updatable = false)
  private boolean eliminatoire;

  @Column(name = "credits_acquis", nullable = false, updatable = false)
  private int creditsAcquis;

  /** Réservé à JPA. */
  protected ResultatEC() {}

  private ResultatEC(InscriptionPedagogique inscriptionPedagogique, BigDecimal noteEC,
      BigDecimal noteRelevee, Reglages p) {
    this.inscriptionPedagogique = Objects.requireNonNull(inscriptionPedagogique,
        "inscriptionPedagogique");
    this.noteEC = noteEC;
    this.noteRelevee = noteRelevee;
    BigDecimal retenue = noteRetenue();
    this.valide = retenue != null && retenue.compareTo(p.noteValidation()) >= 0;
    this.eliminatoire = retenue != null && retenue.compareTo(p.noteEliminatoire()) < 0;
  }

  /** Note calculée, éventuellement relevée par le jury. */
  public static ResultatEC note(InscriptionPedagogique ip, BigDecimal noteEC,
      BigDecimal noteRelevee, Reglages p) {
    return new ResultatEC(ip, Objects.requireNonNull(noteEC, "noteEC"), noteRelevee, p);
  }

  /** Notes manquantes : l'EC est incomplet, ni validé ni éliminatoire, sans crédit. */
  public static ResultatEC incomplet(InscriptionPedagogique ip, Reglages p) {
    return new ResultatEC(ip, null, null, p);
  }

  /** Note relevée par le jury s'il y en a une, sinon la note calculée ; nulle si incomplet. */
  public BigDecimal noteRetenue() {
    return noteRelevee != null ? noteRelevee : noteEC;
  }

  public boolean estIncomplet() {
    return noteRetenue() == null;
  }

  /** Crédits de l'EC dans la maquette. */
  public int getCredits() {
    return getEnseignement().getCredits();
  }

  public Enseignement getEnseignement() {
    return inscriptionPedagogique.getEnseignement();
  }

  public EC getEc() {
    return getEnseignement().getEc();
  }

  /** Niveau de l'UE de l'EC : celui de l'étudiant, ou un niveau antérieur (dette reprise). */
  public Niveau getNiveau() {
    return getEnseignement().getMaquetteUE().getNiveau();
  }

  void rattacherA(ResultatUE ue, int credits) {
    this.resultatUE = ue;
    this.creditsAcquis = credits;
  }

  public ResultatUE getResultatUE() {
    return resultatUE;
  }

  public InscriptionPedagogique getInscriptionPedagogique() {
    return inscriptionPedagogique;
  }

  public BigDecimal getNoteEC() {
    return noteEC;
  }

  public BigDecimal getNoteRelevee() {
    return noteRelevee;
  }

  public boolean isValide() {
    return valide;
  }

  public boolean isEliminatoire() {
    return eliminatoire;
  }

  public int getCreditsAcquis() {
    return creditsAcquis;
  }
}
