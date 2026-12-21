package com.delibera.deliberation.domaine;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.MaquetteUE;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Décision du jury sur la proposition d'une version de situation (CU06). Le jury peut changer
 * toute proposition, motif obligatoire (décision 0021) ; {@code SOUS_CONDITION} exige des UE non
 * validées, et seulement lui.
 */
@Entity
@Table(name = "decision_jury")
public class DecisionJury extends EntiteEcole {

  public static final String MOTIF_OBLIGATOIRE = "MOTIF_OBLIGATOIRE";
  public static final String UE_EXIGEES_INCOHERENTES = "UE_EXIGEES_INCOHERENTES";
  public static final String DECISION_INVALIDE = "DECISION_INVALIDE";

  /** États que le jury choisit librement ; les autres seulement pour confirmer la proposition. */
  private static final Set<EtatDecision> CHOISIS = Set.of(EtatDecision.ADMIS,
      EtatDecision.AJOURNE, EtatDecision.SOUS_CONDITION);

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "proposition_decision_id", nullable = false, updatable = false)
  private PropositionDecision proposition;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "membre_jury_id", nullable = false)
  private MembreJury membre;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private EtatDecision etat;

  @Column(nullable = false, length = 1000)
  private String motif;

  @Column(name = "date_decision", nullable = false)
  private LocalDateTime dateDecision;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "decision_jury_ue",
      joinColumns = @JoinColumn(name = "decision_jury_id"),
      inverseJoinColumns = @JoinColumn(name = "maquette_ue_id"))
  private List<MaquetteUE> uesExigees = new ArrayList<>();

  /** Réservé à JPA. */
  protected DecisionJury() {}

  /**
   * @param uesNonValidees UE de la situation qui ne sont pas validées, seules exigibles
   * @throws RegleMetierException {@code MOTIF_OBLIGATOIRE}, {@code DECISION_INVALIDE},
   *     {@code UE_EXIGEES_INCOHERENTES}
   */
  public DecisionJury(PropositionDecision proposition, MembreJury membre, EtatDecision etat,
      String motif, List<MaquetteUE> uesExigees, Collection<MaquetteUE> uesNonValidees,
      LocalDateTime date) {
    this.proposition = Objects.requireNonNull(proposition, "proposition");
    modifier(membre, etat, motif, uesExigees, uesNonValidees, date);
  }

  /** Nouvelle décision du jury sur la même proposition (avant la clôture). */
  public final void modifier(MembreJury auteur, EtatDecision nouvelEtat, String nouveauMotif,
      List<MaquetteUE> ues, Collection<MaquetteUE> uesNonValidees, LocalDateTime date) {
    if (nouveauMotif == null || nouveauMotif.isBlank()) {
      throw new RegleMetierException(MOTIF_OBLIGATOIRE, "Le motif de la décision est "
          + "obligatoire.");
    }
    if (nouvelEtat == null || nouvelEtat == EtatDecision.A_DELIBERER
        || !CHOISIS.contains(nouvelEtat) && nouvelEtat != proposition.getEtatPropose()) {
      throw new RegleMetierException(DECISION_INVALIDE, "Le jury décide ADMIS, AJOURNE ou "
          + "SOUS_CONDITION, ou confirme la proposition (" + proposition.getEtatPropose()
          + ").");
    }
    List<MaquetteUE> exigees = ues == null ? List.of() : List.copyOf(ues);
    Set<Long> exigibles = uesNonValidees.stream().map(MaquetteUE::getId)
        .collect(Collectors.toSet());
    boolean sousCondition = nouvelEtat == EtatDecision.SOUS_CONDITION;
    if (sousCondition == exigees.isEmpty()
        || exigees.stream().map(MaquetteUE::getId).distinct().count() != exigees.size()
        || !exigees.stream().allMatch(m -> exigibles.contains(m.getId()))) {
      throw new RegleMetierException(UE_EXIGEES_INCOHERENTES, "SOUS_CONDITION exige au moins "
          + "une UE non validée de l'étudiant, chacune une fois ; les autres décisions n'en "
          + "exigent aucune.");
    }
    this.membre = Objects.requireNonNull(auteur, "membre");
    this.etat = nouvelEtat;
    this.motif = nouveauMotif.strip();
    this.uesExigees = new ArrayList<>(exigees);
    this.dateDecision = Objects.requireNonNull(date, "date");
  }

  /** La décision change la proposition (T08). */
  public boolean estDifferenteDe(PropositionDecision p) {
    return etat != p.getEtatPropose();
  }

  public PropositionDecision getProposition() {
    return proposition;
  }

  public MembreJury getMembre() {
    return membre;
  }

  public EtatDecision getEtat() {
    return etat;
  }

  public String getMotif() {
    return motif;
  }

  public LocalDateTime getDateDecision() {
    return dateDecision;
  }

  public List<MaquetteUE> getUesExigees() {
    return Collections.unmodifiableList(uesExigees);
  }
}
