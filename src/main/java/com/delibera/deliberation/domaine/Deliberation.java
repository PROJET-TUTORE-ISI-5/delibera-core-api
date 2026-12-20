package com.delibera.deliberation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.ReglePassage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Délibération d'une année et d'un niveau (une seule par école, décision 0019). Elle fige, à son
 * premier lancement, la version des paramètres et des règles applicables (seuils limites
 * compris) : une règle modifiée ensuite ne la change pas (T09).
 */
@Entity
@Table(name = "deliberation")
public class Deliberation extends EntiteEcole {

  public static final String DELIBERATION_NON_MODIFIABLE = "DELIBERATION_NON_MODIFIABLE";
  public static final String TRANSITION_INTERDITE = "TRANSITION_INTERDITE";

  private static final Set<StatutDeliberation> MODIFIABLES = Set.of(
      StatutDeliberation.EN_PREPARATION, StatutDeliberation.PRE_DELIBEREE,
      StatutDeliberation.EN_SEANCE, StatutDeliberation.ROUVERTE);

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "annee_academique_id", nullable = false, updatable = false)
  private AnneeAcademique annee;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "niveau_id", nullable = false, updatable = false)
  private Niveau niveau;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutDeliberation statut;

  /** Jeu de paramètres figé au premier lancement. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "parametre_deliberation_id")
  private ParametreDeliberation parametres;

  /** Règles figées au premier lancement, dans leur version. */
  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "deliberation_regle",
      joinColumns = @JoinColumn(name = "deliberation_id"),
      inverseJoinColumns = @JoinColumn(name = "regle_passage_id"))
  private List<ReglePassage> regles = new ArrayList<>();

  @Column(name = "date_pre_deliberation")
  private LocalDateTime datePreDeliberation;

  @Column(name = "date_seance")
  private LocalDateTime dateSeance;

  @Column(name = "date_cloture")
  private LocalDateTime dateCloture;

  @Column(name = "date_publication")
  private LocalDate datePublication;

  /** Réservé à JPA. */
  protected Deliberation() {}

  public Deliberation(AnneeAcademique annee, Niveau niveau) {
    this.annee = Objects.requireNonNull(annee, "annee");
    this.niveau = Objects.requireNonNull(niveau, "niveau");
    this.statut = StatutDeliberation.EN_PREPARATION;
  }

  /** Se modifie dans les états EN_PREPARATION, PRE_DELIBEREE, EN_SEANCE et ROUVERTE. */
  public boolean estModifiable() {
    return MODIFIABLES.contains(statut);
  }

  /** Les paramètres et les règles sont figés (premier lancement passé). */
  public boolean estFigee() {
    return parametres != null;
  }

  /**
   * Fige les paramètres et les règles au premier lancement ; sans effet ensuite (T09).
   *
   * @return vrai si la délibération vient d'être figée
   */
  public boolean figer(ParametreDeliberation parametres, List<ReglePassage> regles) {
    if (estFigee()) {
      return false;
    }
    this.parametres = Objects.requireNonNull(parametres, "parametres");
    this.regles = new ArrayList<>(regles);
    return true;
  }

  /**
   * Vérifie qu'une pré-délibération peut être lancée (ou relancée, après de nouvelles notes).
   *
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE} si elle est clôturée,
   *     {@code TRANSITION_INTERDITE} si la séance est ouverte ou rouverte
   */
  public void exigerLancable() {
    if (!estModifiable()) {
      throw new RegleMetierException(DELIBERATION_NON_MODIFIABLE,
          "La délibération est clôturée : seule une réouverture permet de la modifier.");
    }
    if (statut != StatutDeliberation.EN_PREPARATION
        && statut != StatutDeliberation.PRE_DELIBEREE) {
      throw new RegleMetierException(TRANSITION_INTERDITE,
          "La séance est ouverte : la pré-délibération ne peut plus être relancée.");
    }
  }

  /** EN_PREPARATION ou PRE_DELIBEREE → PRE_DELIBEREE (A1). */
  public void marquerPreDeliberee(LocalDateTime date) {
    exigerLancable();
    this.statut = StatutDeliberation.PRE_DELIBEREE;
    this.datePreDeliberation = Objects.requireNonNull(date, "date");
  }

  /** Règle figée la plus précise qui couvre un étudiant (A2) ; vide si aucune. */
  public Optional<ReglePassage> regleApplicable(Long filiereId, Long specialiteId) {
    return ReglePassage.plusPrecise(regles, filiereId, specialiteId);
  }

  public AnneeAcademique getAnnee() {
    return annee;
  }

  public Niveau getNiveau() {
    return niveau;
  }

  public StatutDeliberation getStatut() {
    return statut;
  }

  public ParametreDeliberation getParametres() {
    return parametres;
  }

  public List<ReglePassage> getRegles() {
    return Collections.unmodifiableList(regles);
  }

  public LocalDateTime getDatePreDeliberation() {
    return datePreDeliberation;
  }

  public LocalDateTime getDateSeance() {
    return dateSeance;
  }

  public LocalDateTime getDateCloture() {
    return dateCloture;
  }

  public LocalDate getDatePublication() {
    return datePublication;
  }
}
