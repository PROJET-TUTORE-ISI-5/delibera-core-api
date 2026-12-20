package com.delibera.calcul.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.VariableRegle;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Proposition de décision pour une situation (algorithme A5), avec son explication. Pour un
 * dossier à délibérer, elle suggère des options de relèvement (A6) et recommande des UE
 * prioritaires (A7).
 */
@Entity
@Table(name = "proposition_decision")
public class PropositionDecision extends EntiteEcole {

  private static final Set<VariableRegle> CREDITS =
      Set.of(VariableRegle.CREDITS_ANNUELS, VariableRegle.CREDITS_CUMULES);

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "situation_academique_id", nullable = false, updatable = false)
  private SituationAcademique situation;

  @Enumerated(EnumType.STRING)
  @Column(name = "etat_propose", nullable = false, length = 30, updatable = false)
  private EtatDecision etatPropose;

  @Column(nullable = false, length = 2000, updatable = false)
  private String explication;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "regle_passage_id", nullable = false, updatable = false)
  private ReglePassage regle;

  /** Condition de crédits dérogeable qui a échoué, pour un dossier à délibérer. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "condition_derogee_id", updatable = false)
  private ConditionRegle conditionDerogee;

  @OneToMany(mappedBy = "proposition", cascade = CascadeType.ALL)
  @OrderBy("rang")
  private List<OptionRelevement> options = new ArrayList<>();

  @OneToMany(mappedBy = "proposition", cascade = CascadeType.ALL)
  @OrderBy("rang")
  private List<UEPrioritaire> uesPrioritaires = new ArrayList<>();

  /** Conditions non satisfaites lors du calcul ; non enregistrées (l'explication les décrit). */
  @Transient
  private List<ConditionRegle> echecs = List.of();

  /** Réservé à JPA. */
  protected PropositionDecision() {}

  public PropositionDecision(EtatDecision etatPropose, String explication, ReglePassage regle,
      List<ConditionRegle> echecs) {
    if (etatPropose == EtatDecision.SOUS_CONDITION) {
      throw new IllegalArgumentException("SOUS_CONDITION n'est jamais proposé automatiquement.");
    }
    this.etatPropose = Objects.requireNonNull(etatPropose, "etatPropose");
    this.explication = Objects.requireNonNull(explication, "explication");
    this.regle = Objects.requireNonNull(regle, "regle");
    this.echecs = List.copyOf(echecs);
    this.conditionDerogee = etatPropose != EtatDecision.A_DELIBERER ? null
        : this.echecs.stream()
            .filter(c -> c.isDerogeable() && CREDITS.contains(c.getVariable()))
            .findFirst().orElse(null);
  }

  /**
   * Condition de crédits dérogeable qui a échoué, pour un cas à délibérer : celle que visent les
   * options de relèvement et les UE prioritaires (A1, A6, A7).
   */
  public Optional<ConditionRegle> conditionDerogee() {
    return Optional.ofNullable(conditionDerogee);
  }

  /** Joint les options de relèvement (A6) et les UE prioritaires (A7), déjà classées. */
  public void completer(List<OptionRelevement> options, List<UEPrioritaire> uesPrioritaires) {
    this.options = new ArrayList<>(options);
    this.options.forEach(o -> o.rattacherA(this));
    this.uesPrioritaires = new ArrayList<>(uesPrioritaires);
    this.uesPrioritaires.forEach(u -> u.rattacherA(this));
  }

  void rattacherA(SituationAcademique situation) {
    this.situation = situation;
  }

  public SituationAcademique getSituation() {
    return situation;
  }

  public EtatDecision getEtatPropose() {
    return etatPropose;
  }

  public String getExplication() {
    return explication;
  }

  public ReglePassage getRegle() {
    return regle;
  }

  /** Conditions non satisfaites, dans l'ordre de la règle ; vide après relecture en base. */
  public List<ConditionRegle> getEchecs() {
    return echecs;
  }

  public List<OptionRelevement> getOptions() {
    return Collections.unmodifiableList(options);
  }

  public List<UEPrioritaire> getUesPrioritaires() {
    return Collections.unmodifiableList(uesPrioritaires);
  }
}
