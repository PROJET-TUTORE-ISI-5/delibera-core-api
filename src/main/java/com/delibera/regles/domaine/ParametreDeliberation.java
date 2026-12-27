package com.delibera.regles.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * Jeu de paramètres de délibération d'une année (CU13, BF17) : comment on calcule. Il porte sur
 * toute l'école, un cycle ou un niveau ; le plus précis s'applique (algorithme A2).
 *
 * <p>Versionné : l'année et la portée ne changent pas d'une version à l'autre. Un jeu figé par une
 * délibération ne se modifie plus : sa modification crée une nouvelle version.
 */
@Entity
@Table(name = "parametre_deliberation")
public class ParametreDeliberation extends EntiteEcole {

  public static final String PORTEE_INVALIDE = "PORTEE_INVALIDE";
  public static final String PARAMETRES_NON_MODIFIABLES = "PARAMETRES_NON_MODIFIABLES";
  public static final String PARAMETRES_NON_ACTIVABLES = "PARAMETRES_NON_ACTIVABLES";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique annee;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "cycle_id", updatable = false)
  private Cycle cycle;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "niveau_id", updatable = false)
  private Niveau niveau;

  @Column(nullable = false)
  private int version;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutVersion statut;

  @Column(name = "date_activation")
  private LocalDateTime dateActivation;

  @Column(name = "credits_annee", nullable = false)
  private int creditsAnnee;

  @Column(name = "note_validation", nullable = false, precision = 5, scale = 2)
  private BigDecimal noteValidation;

  @Column(name = "note_eliminatoire", nullable = false, precision = 5, scale = 2)
  private BigDecimal noteEliminatoire;

  @Column(name = "capitalisation_ec", nullable = false)
  private boolean capitalisationEC;

  @Enumerated(EnumType.STRING)
  @Column(name = "mode_rattrapage", nullable = false, length = 20)
  private ModeRattrapage modeRattrapage;

  @Enumerated(EnumType.STRING)
  @Column(name = "mode_moyenne", nullable = false, length = 30)
  private ModeMoyenne modeMoyenne;

  @Enumerated(EnumType.STRING)
  @Column(name = "combinaison_cc", nullable = false, length = 20)
  private CombinaisonCC combinaisonCC;

  @Enumerated(EnumType.STRING)
  @Column(name = "traitement_absence", nullable = false, length = 20)
  private TraitementAbsence traitementAbsence;

  @Column(name = "delai_reclamation_jours", nullable = false)
  private int delaiReclamationJours;

  @Column(name = "historique_annees", nullable = false)
  private int historiqueAnnees;

  /** Crédits réputés acquis ajoutés au cumul (décision 0040). */
  @Column(name = "presumer_credits_anterieurs", nullable = false)
  private boolean presumerCreditsAnterieurs;

  /** Niveaux précédents réputés acquis à l'entrée d'une filière (décision 0042). */
  @Column(name = "presumer_tronc_commun", nullable = false)
  private boolean presumerTroncCommun;

  /** Réservé à JPA. */
  protected ParametreDeliberation() {}

  /**
   * Brouillon de la version 1.
   *
   * @param cycle cycle visé, pour la portée {@code CYCLE} seulement
   * @param niveau niveau visé, pour la portée {@code NIVEAU} seulement
   * @throws RegleMetierException {@code PORTEE_INVALIDE}
   */
  public ParametreDeliberation(AnneeAcademique annee, PorteeParametres portee, Cycle cycle,
      Niveau niveau, Reglages reglages) {
    Objects.requireNonNull(portee, "portee");
    if ((portee == PorteeParametres.CYCLE) != (cycle != null)
        || (portee == PorteeParametres.NIVEAU) != (niveau != null)) {
      throw new RegleMetierException(PORTEE_INVALIDE, switch (portee) {
        case ECOLE -> "Un jeu de toute l'école ne vise ni cycle ni niveau.";
        case CYCLE -> "Choisissez le cycle de la portée, et lui seul.";
        case NIVEAU -> "Choisissez le niveau de la portée, et lui seul.";
      });
    }
    this.annee = Objects.requireNonNull(annee, "annee");
    this.cycle = cycle;
    this.niveau = niveau;
    this.version = 1;
    this.statut = StatutVersion.BROUILLON;
    appliquer(reglages);
  }

  /**
   * Remplace les réglages.
   *
   * @param figee le jeu est figé par une délibération
   * @throws ConflitException {@code PARAMETRES_NON_MODIFIABLES} pour un jeu archivé ou figé
   */
  public void modifier(Reglages reglages, boolean figee) {
    if (!estModifiable(figee)) {
      throw new ConflitException(PARAMETRES_NON_MODIFIABLES, "La version " + version
          + " de ce jeu ne se modifie plus : créez une nouvelle version.");
    }
    appliquer(reglages);
  }

  /** Brouillon de la version donnée, même année et même portée, avec les réglages donnés. */
  public ParametreDeliberation nouvelleVersion(int numero, Reglages reglages) {
    ParametreDeliberation copie = new ParametreDeliberation();
    copie.annee = annee;
    copie.cycle = cycle;
    copie.niveau = niveau;
    copie.version = numero;
    copie.statut = StatutVersion.BROUILLON;
    copie.appliquer(reglages);
    return copie;
  }

  /** @throws ConflitException {@code PARAMETRES_NON_ACTIVABLES} hors brouillon */
  public void verifierActivable() {
    if (statut != StatutVersion.BROUILLON) {
      throw new ConflitException(PARAMETRES_NON_ACTIVABLES,
          "Seul un brouillon s'active ; cette version est " + statut.name().toLowerCase() + ".");
    }
  }

  /**
   * Active le brouillon. L'appelant archive d'abord le jeu actif de même portée (un seul par
   * portée et par année, index unique).
   *
   * @throws ConflitException {@code PARAMETRES_NON_ACTIVABLES} hors brouillon
   */
  public void activer(LocalDateTime maintenant) {
    verifierActivable();
    this.statut = StatutVersion.ACTIVE;
    this.dateActivation = maintenant;
  }

  /** Remplacé par une version activée de même portée. */
  public void archiver() {
    this.statut = StatutVersion.ARCHIVEE;
  }

  /**
   * Un brouillon se modifie, ainsi qu'un jeu actif qu'aucune délibération n'a encore figé.
   *
   * @param figee le jeu est figé par une délibération
   */
  public boolean estModifiable(boolean figee) {
    return statut == StatutVersion.BROUILLON || (statut == StatutVersion.ACTIVE && !figee);
  }

  /** Toute l'école, un cycle ou un niveau, d'après la cible. */
  public PorteeParametres getPortee() {
    return niveau != null ? PorteeParametres.NIVEAU
        : cycle != null ? PorteeParametres.CYCLE : PorteeParametres.ECOLE;
  }

  /** Niveau 3, cycle 2, école 1 : le plus précis s'applique (A2). */
  public int getPrecision() {
    return getPortee().getPrecision();
  }

  /** Même année et même portée. */
  public boolean memePortee(ParametreDeliberation autre) {
    return Entites.meme(annee, autre.annee) && Entites.meme(cycle, autre.cycle)
        && Entites.meme(niveau, autre.niveau);
  }

  /** Le jeu s'applique à ce niveau, s'il n'en existe pas de plus précis (A2). */
  public boolean couvre(Niveau vise) {
    return switch (getPortee()) {
      case NIVEAU -> Entites.meme(niveau, vise);
      case CYCLE -> Entites.meme(cycle, vise.getCycle());
      case ECOLE -> true;
    };
  }

  /**
   * Algorithme A2 : parmi des jeux actifs d'une même année, celui qui s'applique au niveau, du
   * plus précis au plus général (niveau, puis cycle, puis école).
   */
  public static Optional<ParametreDeliberation> plusPrecis(
      Collection<ParametreDeliberation> actifs, Niveau niveau) {
    return actifs.stream().filter(j -> j.couvre(niveau))
        .max(Comparator.comparingInt(ParametreDeliberation::getPrecision));
  }

  public Reglages getReglages() {
    return new Reglages(creditsAnnee, noteValidation, noteEliminatoire, capitalisationEC,
        modeRattrapage, modeMoyenne, combinaisonCC, traitementAbsence, delaiReclamationJours,
        historiqueAnnees, presumerCreditsAnterieurs, presumerTroncCommun);
  }

  private void appliquer(Reglages r) {
    Objects.requireNonNull(r, "reglages");
    this.creditsAnnee = r.creditsAnnee();
    this.noteValidation = r.noteValidation();
    this.noteEliminatoire = r.noteEliminatoire();
    this.capitalisationEC = r.capitalisationEC();
    this.modeRattrapage = r.modeRattrapage();
    this.modeMoyenne = r.modeMoyenne();
    this.combinaisonCC = r.combinaisonCC();
    this.traitementAbsence = r.traitementAbsence();
    this.delaiReclamationJours = r.delaiReclamationJours();
    this.historiqueAnnees = r.historiqueAnnees();
    this.presumerCreditsAnterieurs = r.presumerCreditsAnterieurs();
    this.presumerTroncCommun = r.presumerTroncCommun();
  }

  public boolean isPresumerTroncCommun() {
    return presumerTroncCommun;
  }

  public boolean isPresumerCreditsAnterieurs() {
    return presumerCreditsAnterieurs;
  }

  public AnneeAcademique getAnnee() {
    return annee;
  }

  public Cycle getCycle() {
    return cycle;
  }

  public Niveau getNiveau() {
    return niveau;
  }

  public int getVersion() {
    return version;
  }

  public StatutVersion getStatut() {
    return statut;
  }

  public LocalDateTime getDateActivation() {
    return dateActivation;
  }

  public int getCreditsAnnee() {
    return creditsAnnee;
  }

  public BigDecimal getNoteValidation() {
    return noteValidation;
  }

  public BigDecimal getNoteEliminatoire() {
    return noteEliminatoire;
  }

  public boolean isCapitalisationEC() {
    return capitalisationEC;
  }

  public ModeRattrapage getModeRattrapage() {
    return modeRattrapage;
  }

  public ModeMoyenne getModeMoyenne() {
    return modeMoyenne;
  }

  public CombinaisonCC getCombinaisonCC() {
    return combinaisonCC;
  }

  public TraitementAbsence getTraitementAbsence() {
    return traitementAbsence;
  }

  public int getDelaiReclamationJours() {
    return delaiReclamationJours;
  }

  public int getHistoriqueAnnees() {
    return historiqueAnnees;
  }
}
