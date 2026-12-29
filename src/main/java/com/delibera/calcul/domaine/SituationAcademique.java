package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.regles.domaine.ContexteEvaluation;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/**
 * Situation d'un étudiant pour une délibération (algorithme A4) : résultats des UE, crédits
 * annuels et cumulés, dettes, moyenne. Calculée en mémoire par {@code CalculService}, puis
 * enregistrée par {@code SituationService} (M7) : une nouvelle version à chaque recalcul, une
 * seule en vigueur par inscription et par délibération.
 */
@Entity
@Table(name = "situation_academique")
public class SituationAcademique extends EntiteEcole {

  /** Délibération (M7) ; sans clé étrangère tant que M7 n'existe pas (décision 0017). */
  @Column(name = "deliberation_id", nullable = false, updatable = false)
  private Long deliberationId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "inscription_annuelle_id", nullable = false, updatable = false)
  private InscriptionAnnuelle inscriptionAnnuelle;

  @Column(name = "version", nullable = false, updatable = false)
  private int numeroVersion;

  @Column(name = "en_vigueur", nullable = false)
  private boolean enVigueur;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "version_precedente_id", updatable = false)
  private SituationAcademique versionPrecedente;

  @OneToMany(mappedBy = "situation", cascade = CascadeType.ALL)
  @OrderBy("id")
  @BatchSize(size = 50)
  private List<ResultatUE> resultatsUE = new ArrayList<>();

  @OneToMany(mappedBy = "situation", cascade = CascadeType.ALL)
  @OrderBy("id")
  @BatchSize(size = 50)
  private List<Dette> dettes = new ArrayList<>();

  @OneToOne(mappedBy = "situation", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
  private PropositionDecision proposition;

  @Column(name = "credits_annuels", nullable = false, updatable = false)
  private int creditsAnnuels;

  @Column(name = "credits_cumules", nullable = false, updatable = false)
  private int creditsCumules;

  /** Part des crédits cumulés réputée acquise, sans acquis enregistré (décision 0040). */
  @Column(name = "credits_reputes", nullable = false, updatable = false)
  private int creditsReputes;

  @Column(name = "dette_totale", nullable = false, updatable = false)
  private int detteTotale;

  @Column(precision = 4, scale = 2, updatable = false)
  private BigDecimal moyenne;

  @Column(name = "date_calcul", updatable = false)
  private LocalDateTime dateCalcul;

  /** Crédits annuels sans les notes de rattrapage (décision 0031) ; nuls avant V26. */
  @Column(name = "credits_annuels_session_normale", updatable = false)
  private Integer creditsAnnuelsSessionNormale;

  /** Réservé à JPA. */
  protected SituationAcademique() {}

  public SituationAcademique(InscriptionAnnuelle inscriptionAnnuelle, List<ResultatUE> resultatsUE,
      List<Dette> dettes, int creditsAnnuels, int creditsCumules, BigDecimal moyenne) {
    this(inscriptionAnnuelle, resultatsUE, dettes, creditsAnnuels, creditsCumules, 0, moyenne);
  }

  /**
   * Situation calculée.
   *
   * @param creditsReputes part de {@code creditsCumules} réputée acquise (décision 0040)
   */
  public SituationAcademique(InscriptionAnnuelle inscriptionAnnuelle, List<ResultatUE> resultatsUE,
      List<Dette> dettes, int creditsAnnuels, int creditsCumules, int creditsReputes,
      BigDecimal moyenne) {
    this.creditsReputes = creditsReputes;
    this.inscriptionAnnuelle = Objects.requireNonNull(inscriptionAnnuelle, "inscriptionAnnuelle");
    this.resultatsUE = new ArrayList<>(resultatsUE);
    this.resultatsUE.forEach(r -> r.rattacherA(this));
    this.dettes = new ArrayList<>(dettes);
    this.dettes.forEach(d -> d.rattacherA(this));
    this.creditsAnnuels = creditsAnnuels;
    this.creditsCumules = creditsCumules;
    this.detteTotale = this.dettes.stream().mapToInt(Dette::getCredits).sum();
    this.moyenne = moyenne;
  }

  /**
   * Prépare l'enregistrement : version 1, ou version suivante de la situation en vigueur, qui ne
   * l'est plus. La proposition est rattachée à cette situation.
   *
   * @param precedente situation en vigueur pour la même inscription et la même délibération
   * @throws IllegalStateException si la situation est déjà enregistrée, ou si la précédente ne
   *     porte pas sur la même inscription et la même délibération ou n'est plus en vigueur
   */
  public void enregistrer(Long deliberationId, SituationAcademique precedente,
      PropositionDecision proposition, LocalDateTime dateCalcul) {
    if (this.deliberationId != null) {
      throw new IllegalStateException("Situation déjà enregistrée.");
    }
    if (precedente != null && (!precedente.enVigueur
        || !Objects.equals(precedente.deliberationId, deliberationId)
        || !Objects.equals(precedente.inscriptionAnnuelle.getId(), inscriptionAnnuelle.getId()))) {
      throw new IllegalStateException(
          "La version précédente doit être la situation en vigueur du même étudiant.");
    }
    this.deliberationId = Objects.requireNonNull(deliberationId, "deliberationId");
    this.numeroVersion = precedente == null ? 1 : precedente.numeroVersion + 1;
    this.versionPrecedente = precedente;
    this.enVigueur = true;
    this.dateCalcul = Objects.requireNonNull(dateCalcul, "dateCalcul");
    this.proposition = Objects.requireNonNull(proposition, "proposition");
    proposition.rattacherA(this);
    if (precedente != null) {
      precedente.enVigueur = false;
    }
  }

  /**
   * Retient ce que la situation aurait été sans les notes de rattrapage, pour les statistiques
   * (décision 0031) : crédits annuels et UE validées en session normale.
   *
   * @param sessionNormale la même situation calculée sans les notes de rattrapage
   * @param maquettesAuRattrapage UE (maquettes) dont un EC a une note de rattrapage retenue
   */
  public void retenirSessionNormale(SituationAcademique sessionNormale,
      Set<Long> maquettesAuRattrapage) {
    if (deliberationId != null) {
      throw new IllegalStateException("Situation déjà enregistrée.");
    }
    Map<Long, Boolean> validees = new HashMap<>();
    sessionNormale.resultatsUE.forEach(r -> validees.put(r.getMaquetteUE().getId(),
        r.isValide()));
    this.creditsAnnuelsSessionNormale = sessionNormale.creditsAnnuels;
    resultatsUE.forEach(r -> r.retenirSessionNormale(
        validees.getOrDefault(r.getMaquetteUE().getId(), false),
        maquettesAuRattrapage.contains(r.getMaquetteUE().getId())));
  }

  /** Valeurs auxquelles s'applique une règle de passage (M4). */
  public ContexteEvaluation versContexte() {
    Map<Long, Integer> dettesParNiveau = new HashMap<>();
    dettes.forEach(d -> dettesParNiveau.merge(d.getNiveauOrigine().getId(), d.getCredits(),
        Integer::sum));
    Set<Long> uesValidees = new HashSet<>();
    resultatsUE.stream().filter(ResultatUE::isValide)
        .forEach(r -> uesValidees.add(r.getMaquetteUE().getUe().getId()));
    return new ContexteEvaluation(creditsAnnuels, creditsCumules, dettesParNiveau, moyenne,
        uesValidees);
  }

  /**
   * Contexte sans les notes de rattrapage, d'après ce que la situation a retenu (décision 0031) :
   * crédits annuels et UE validées en session normale ; crédits cumulés corrigés d'autant. La
   * moyenne, non retenue, reste celle de la situation. Vide pour une situation qui n'a rien
   * retenu.
   */
  public Optional<ContexteEvaluation> versContexteSessionNormale() {
    if (creditsAnnuelsSessionNormale == null) {
      return Optional.empty();
    }
    ContexteEvaluation avec = versContexte();
    Set<Long> uesValidees = new HashSet<>();
    resultatsUE.stream().filter(r -> Boolean.TRUE.equals(r.getValideSessionNormale()))
        .forEach(r -> uesValidees.add(r.getMaquetteUE().getUe().getId()));
    return Optional.of(new ContexteEvaluation(creditsAnnuelsSessionNormale,
        creditsCumules - creditsAnnuels + creditsAnnuelsSessionNormale, avec.dettesParNiveau(),
        moyenne, uesValidees));
  }

  /** Des notes manquent : le dossier est signalé incomplet (CU04). */
  public boolean estIncomplete() {
    return resultatsUE.stream().anyMatch(ResultatUE::estIncomplet);
  }

  /** Crédits dus, toutes dettes confondues. */
  public int getDetteTotale() {
    return detteTotale;
  }

  public List<ResultatEC> getResultatsEC() {
    return resultatsUE.stream().flatMap(r -> r.getResultatsEC().stream()).toList();
  }

  public Long getDeliberationId() {
    return deliberationId;
  }

  public InscriptionAnnuelle getInscriptionAnnuelle() {
    return inscriptionAnnuelle;
  }

  /** Version métier (1, 2…), distincte du verrou optimiste. */
  public int getNumeroVersion() {
    return numeroVersion;
  }

  public boolean isEnVigueur() {
    return enVigueur;
  }

  public SituationAcademique getVersionPrecedente() {
    return versionPrecedente;
  }

  public PropositionDecision getProposition() {
    return proposition;
  }

  public LocalDateTime getDateCalcul() {
    return dateCalcul;
  }

  public List<ResultatUE> getResultatsUE() {
    return Collections.unmodifiableList(resultatsUE);
  }

  public List<Dette> getDettes() {
    return Collections.unmodifiableList(dettes);
  }

  public int getCreditsAnnuels() {
    return creditsAnnuels;
  }

  public int getCreditsCumules() {
    return creditsCumules;
  }

  /** Part des crédits cumulés réputée acquise (décision 0040) ; 0 sans présomption. */
  public int getCreditsReputes() {
    return creditsReputes;
  }

  public BigDecimal getMoyenne() {
    return moyenne;
  }

  /** Crédits annuels sans les notes de rattrapage ; nuls si calculée avant la décision 0031. */
  public Integer getCreditsAnnuelsSessionNormale() {
    return creditsAnnuelsSessionNormale;
  }
}
