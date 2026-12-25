package com.delibera.deliberation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.securite.domaine.QualiteJury;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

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
  public static final String JURY_INVALIDE = "JURY_INVALIDE";
  public static final String PRE_DELIBERATION_A_RELANCER = "PRE_DELIBERATION_A_RELANCER";

  /** États où les versions suivent les paramètres et règles actifs (décision 0041). */
  private static final Set<StatutDeliberation> NON_FIGEES = Set.of(
      StatutDeliberation.EN_PREPARATION, StatutDeliberation.PRE_DELIBEREE);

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

  /**
   * Jeu de paramètres retenu au dernier lancement de la pré-délibération, figé à l'ouverture de
   * la séance (décision 0041).
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "parametre_deliberation_id")
  private ParametreDeliberation parametres;

  /** Verrou du jeu au dernier lancement : un jeu modifié sur place depuis se repère. */
  @Column(name = "parametres_verrou")
  private Integer parametresVerrou;

  /** Règles retenues au dernier lancement, dans leur version, figées à l'ouverture de la séance. */
  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "deliberation_regle",
      joinColumns = @JoinColumn(name = "deliberation_id"),
      inverseJoinColumns = @JoinColumn(name = "regle_passage_id"))
  private List<ReglePassage> regles = new ArrayList<>();

  /** Jury : exactement un président, au moins un membre (CU17). */
  @OneToMany(mappedBy = "deliberation", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("id")
  @BatchSize(size = 50)
  private List<MembreJury> jury = new ArrayList<>();

  @Column(name = "date_pre_deliberation")
  private LocalDateTime datePreDeliberation;

  @Column(name = "date_seance")
  private LocalDateTime dateSeance;

  @Column(name = "date_cloture")
  private LocalDateTime dateCloture;

  @Column(name = "date_publication")
  private LocalDate datePublication;

  /** Dernière réouverture (CU14) ; nulle si la délibération n'a jamais été rouverte. */
  @Column(name = "date_reouverture")
  private LocalDateTime dateReouverture;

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

  /** Une pré-délibération a été lancée : paramètres et règles sont retenus. */
  public boolean aDesVersions() {
    return parametres != null;
  }

  /**
   * Les paramètres et les règles sont figés : la séance est ouverte, ou la délibération est allée
   * au-delà (décision 0041). Avant, chaque lancement reprend les versions actives.
   */
  public boolean estFigee() {
    return aDesVersions() && !NON_FIGEES.contains(statut);
  }

  /**
   * Retient les paramètres et règles actifs, à chaque lancement de la pré-délibération tant que la
   * séance n'est pas ouverte (décision 0041).
   *
   * @return vrai si les versions retenues changent (premier lancement, ou nouvelles versions)
   * @throws RegleMetierException comme {@link #exigerLancable()}
   */
  public boolean retenirVersions(ParametreDeliberation parametres, List<ReglePassage> regles) {
    exigerLancable();
    Objects.requireNonNull(parametres, "parametres");
    boolean change = !memesVersions(parametres, regles);
    this.parametres = parametres;
    this.parametresVerrou = parametres.getVerrou();
    this.regles = new ArrayList<>(regles);
    return change;
  }

  /**
   * Avant d'ouvrir la séance : les situations ont été calculées avec les paramètres et règles
   * actifs, sans modification depuis (décision 0041).
   *
   * @throws RegleMetierException {@code PRE_DELIBERATION_A_RELANCER} sinon
   */
  public void exigerVersionsAJour(ParametreDeliberation actifs, List<ReglePassage> actives) {
    if (!memesVersions(actifs, actives)) {
      throw new RegleMetierException(PRE_DELIBERATION_A_RELANCER, "Les paramètres ou les "
          + "règles de passage ont changé depuis la pré-délibération : relancez-la avant "
          + "d'ouvrir la séance.");
    }
  }

  private boolean memesVersions(ParametreDeliberation p, List<ReglePassage> r) {
    if (parametres == null || p == null || !Objects.equals(parametres.getId(), p.getId())
        || !Objects.equals(parametresVerrou, p.getVerrou())) {
      return false;
    }
    Set<Long> retenues = new HashSet<>();
    regles.forEach(x -> retenues.add(x.getId()));
    Set<Long> actives = new HashSet<>();
    r.forEach(x -> actives.add(x.getId()));
    return retenues.equals(actives);
  }

  /**
   * Vérifie qu'une pré-délibération peut être lancée (ou relancée, après de nouvelles notes).
   *
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE} si elle est clôturée,
   *     {@code TRANSITION_INTERDITE} si la séance est ouverte ou rouverte
   */
  public void exigerLancable() {
    exigerModifiable();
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

  /**
   * Compose le jury : exactement un président, au moins un membre, chacun une seule fois. Une
   * personne déjà désignée garde sa désignation (sa date change si sa qualité change) ; les
   * autres sont retirées.
   *
   * @return personnes nouvellement désignées ou dont la qualité change, à prévenir
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE} si elle est clôturée,
   *     {@code JURY_INVALIDE} si la composition ne respecte pas ces règles
   */
  public List<MembreJury> constituerJury(Long presidentId, List<Long> membreIds,
      LocalDate date) {
    exigerModifiable();
    if (presidentId == null) {
      throw new RegleMetierException(JURY_INVALIDE, "Le jury doit avoir un président.");
    }
    if (membreIds == null || membreIds.isEmpty()) {
      throw new RegleMetierException(JURY_INVALIDE, "Le jury doit avoir au moins un membre.");
    }
    Map<Long, QualiteJury> voulu = new LinkedHashMap<>();
    voulu.put(presidentId, QualiteJury.PRESIDENT);
    for (Long membreId : membreIds) {
      if (membreId == null || voulu.putIfAbsent(membreId, QualiteJury.MEMBRE) != null) {
        throw new RegleMetierException(JURY_INVALIDE,
            "Chaque personne n'est désignée qu'une fois, avec une seule qualité.");
      }
    }
    jury.removeIf(m -> !voulu.containsKey(m.getUtilisateurId()));
    List<MembreJury> aPrevenir = new ArrayList<>();
    voulu.forEach((utilisateurId, qualite) -> {
      Optional<MembreJury> existant = membre(utilisateurId);
      if (existant.isEmpty()) {
        MembreJury nouveau = new MembreJury(this, utilisateurId, qualite, date);
        jury.add(nouveau);
        aPrevenir.add(nouveau);
      } else if (existant.get().getQualite() != qualite) {
        existant.get().requalifier(qualite, date);
        aPrevenir.add(existant.get());
      }
    });
    return aPrevenir;
  }

  /** Un président et au moins un membre sont désignés. */
  public boolean estJuryConstitue() {
    return jury.stream().filter(MembreJury::estPresident).count() == 1
        && jury.stream().anyMatch(m -> !m.estPresident());
  }

  /** Personne désignée dans le jury, si elle l'est. */
  public Optional<MembreJury> membre(Long utilisateurId) {
    return jury.stream().filter(m -> m.getUtilisateurId().equals(utilisateurId)).findFirst();
  }

  /**
   * PRE_DELIBEREE → EN_SEANCE (décision 0019).
   *
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE} si elle est clôturée,
   *     {@code TRANSITION_INTERDITE} hors PRE_DELIBEREE, {@code JURY_INVALIDE} sans jury constitué
   */
  public void ouvrirSeance(LocalDateTime date) {
    exigerModifiable();
    if (statut != StatutDeliberation.PRE_DELIBEREE) {
      throw new RegleMetierException(TRANSITION_INTERDITE,
          "Seule une délibération pré-délibérée peut ouvrir sa séance.");
    }
    if (!estJuryConstitue()) {
      throw new RegleMetierException(JURY_INVALIDE,
          "Le jury doit être constitué avant l'ouverture de la séance.");
    }
    this.statut = StatutDeliberation.EN_SEANCE;
    this.dateSeance = Objects.requireNonNull(date, "date");
  }

  /**
   * Le jury statue et relève des notes en séance, ou après une réouverture.
   *
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE} si elle est clôturée,
   *     {@code TRANSITION_INTERDITE} si la séance n'est pas ouverte
   */
  public void exigerEnSeance() {
    exigerModifiable();
    if (statut != StatutDeliberation.EN_SEANCE && statut != StatutDeliberation.ROUVERTE) {
      throw new RegleMetierException(TRANSITION_INTERDITE,
          "Le jury statue une fois la séance ouverte.");
    }
  }

  /**
   * EN_SEANCE ou ROUVERTE → CLOTUREE (CU08). L'appelant vérifie avant qu'aucun dossier n'est en
   * attente. Une publication antérieure ne vaut plus : les résultats se publient à nouveau.
   *
   * @throws RegleMetierException {@code DELIBERATION_NON_MODIFIABLE},
   *     {@code TRANSITION_INTERDITE}
   */
  public void cloturer(LocalDateTime date) {
    exigerEnSeance();
    this.statut = StatutDeliberation.CLOTUREE;
    this.dateCloture = Objects.requireNonNull(date, "date");
    this.datePublication = null;
  }

  /**
   * Publie les résultats d'une délibération clôturée : ouvre le délai de réclamation (décision
   * 0019).
   *
   * @throws RegleMetierException {@code TRANSITION_INTERDITE} si elle n'est pas clôturée ou déjà
   *     publiée
   */
  public void publier(LocalDate date) {
    if (statut != StatutDeliberation.CLOTUREE || datePublication != null) {
      throw new RegleMetierException(TRANSITION_INTERDITE, statut != StatutDeliberation.CLOTUREE
          ? "Seule une délibération clôturée se publie."
          : "Les résultats sont déjà publiés depuis le " + datePublication + ".");
    }
    this.datePublication = Objects.requireNonNull(date, "date");
  }

  /**
   * CLOTUREE → ROUVERTE (CU14), après publication : le jury peut de nouveau statuer, relever et
   * recalculer ; une nouvelle validation clôture à nouveau.
   *
   * @throws RegleMetierException {@code TRANSITION_INTERDITE} si elle n'est pas clôturée et
   *     publiée
   */
  public void rouvrir(LocalDateTime date) {
    if (statut != StatutDeliberation.CLOTUREE || datePublication == null) {
      throw new RegleMetierException(TRANSITION_INTERDITE, "Seule une délibération clôturée "
          + "et publiée se rouvre.");
    }
    this.statut = StatutDeliberation.ROUVERTE;
    this.dateReouverture = Objects.requireNonNull(date, "date");
  }

  /** Les réclamations se déposent après la publication, tant qu'elle n'est pas annulée. */
  public boolean estPubliee() {
    return datePublication != null;
  }

  private void exigerModifiable() {
    if (!estModifiable()) {
      throw new RegleMetierException(DELIBERATION_NON_MODIFIABLE,
          "La délibération est clôturée : seule une réouverture permet de la modifier.");
    }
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

  public List<MembreJury> getJury() {
    return Collections.unmodifiableList(jury);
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

  public LocalDateTime getDateReouverture() {
    return dateReouverture;
  }

  public LocalDate getDatePublication() {
    return datePublication;
  }
}
