package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.Reglages;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.hibernate.annotations.BatchSize;

/**
 * Résultat d'une UE (algorithme A4) : moyenne de ses EC, validation, crédits acquis. Une UE
 * validée donne tous ses crédits ; sinon, seuls ses EC validés sont crédités si la capitalisation
 * est permise.
 */
@Entity
@Table(name = "resultat_ue")
public class ResultatUE extends EntiteEcole {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "situation_academique_id", nullable = false, updatable = false)
  private SituationAcademique situation;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "maquette_ue_id", nullable = false, updatable = false)
  private MaquetteUE maquetteUE;

  @OneToMany(mappedBy = "resultatUE", cascade = CascadeType.ALL)
  @OrderBy("id")
  @BatchSize(size = 50)
  private List<ResultatEC> resultatsEC = new ArrayList<>();

  @Column(nullable = false, updatable = false)
  private boolean complete;

  @Column(precision = 4, scale = 2, updatable = false)
  private BigDecimal moyenne;

  @Column(nullable = false, updatable = false)
  private boolean valide;

  @Column(name = "credits_acquis", nullable = false, updatable = false)
  private int creditsAcquis;

  /** UE validée sans les notes de rattrapage (décision 0031) ; nul avant V26. */
  @Column(name = "valide_session_normale", updatable = false)
  private Boolean valideSessionNormale;

  /** Un EC de l'UE a une note de rattrapage retenue (décision 0031) ; nul avant V26. */
  @Column(name = "presentee_rattrapage", updatable = false)
  private Boolean presenteeRattrapage;

  /** Réservé à JPA. */
  protected ResultatUE() {}

  /**
   * @param complete l'étudiant suit tous les enseignements de l'UE ; une UE incomplète (dette
   *     reprise en partie) n'est jamais validée en bloc
   */
  public ResultatUE(MaquetteUE maquetteUE, List<ResultatEC> resultatsEC, boolean complete,
      Reglages p) {
    this.maquetteUE = Objects.requireNonNull(maquetteUE, "maquetteUE");
    this.resultatsEC = new ArrayList<>(resultatsEC);
    this.complete = complete;
    this.moyenne = moyenne(this.resultatsEC, p.modeMoyenne());
    this.valide = complete && moyenne != null && moyenne.compareTo(p.noteValidation()) >= 0
        && this.resultatsEC.stream().noneMatch(ResultatEC::isEliminatoire);
    int credits = 0;
    for (ResultatEC ec : this.resultatsEC) {
      int acquis = valide || (p.capitalisationEC() && ec.isValide()) ? ec.getCredits() : 0;
      ec.rattacherA(this, acquis);
      credits += acquis;
    }
    this.creditsAcquis = credits;
  }

  /** Moyenne des notes retenues ; nulle si un EC est incomplet. */
  private static BigDecimal moyenne(List<ResultatEC> ecs, ModeMoyenne mode) {
    if (ecs.isEmpty() || ecs.stream().anyMatch(ResultatEC::estIncomplet)) {
      return null;
    }
    BigDecimal somme = BigDecimal.ZERO;
    BigDecimal poids = BigDecimal.ZERO;
    for (ResultatEC ec : ecs) {
      BigDecimal coefficient = mode == ModeMoyenne.PONDEREE_PAR_CREDITS
          ? BigDecimal.valueOf(ec.getCredits()) : BigDecimal.ONE;
      somme = somme.add(ec.noteRetenue().multiply(coefficient));
      poids = poids.add(coefficient);
    }
    return poids.signum() == 0 ? null : Arrondi.final2(Arrondi.diviser(somme, poids));
  }

  void retenirSessionNormale(boolean valideSessionNormale, boolean presenteeRattrapage) {
    this.valideSessionNormale = valideSessionNormale;
    this.presenteeRattrapage = presenteeRattrapage;
  }

  void rattacherA(SituationAcademique situation) {
    this.situation = situation;
  }

  /** Crédits de l'UE dans la maquette (somme de ses enseignements). */
  public int getCredits() {
    return maquetteUE.getCredits();
  }

  public boolean estIncomplet() {
    return resultatsEC.stream().anyMatch(ResultatEC::estIncomplet);
  }

  public SituationAcademique getSituation() {
    return situation;
  }

  public MaquetteUE getMaquetteUE() {
    return maquetteUE;
  }

  public List<ResultatEC> getResultatsEC() {
    return Collections.unmodifiableList(resultatsEC);
  }

  public boolean isComplete() {
    return complete;
  }

  public BigDecimal getMoyenne() {
    return moyenne;
  }

  public boolean isValide() {
    return valide;
  }

  public int getCreditsAcquis() {
    return creditsAcquis;
  }

  public Boolean getValideSessionNormale() {
    return valideSessionNormale;
  }

  public Boolean getPresenteeRattrapage() {
    return presenteeRattrapage;
  }
}
