package com.delibera.regles.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import org.hibernate.annotations.BatchSize;

/**
 * Règle de passage d'un niveau au suivant (CU02, BF04) : conditions combinées toutes en ET ou
 * toutes en OU, seuils limites compris. Elle dit qui passe ; elle ne contient aucune valeur écrite
 * dans le code (BNF02).
 *
 * <p>Versionnée : le couple (code, version) est unique dans l'école. Un brouillon se modifie ; une
 * version active ou archivée ne change plus, et sa modification crée une nouvelle version (T09).
 */
@Entity
@Table(name = "regle_passage")
public class ReglePassage extends EntiteEcole {

  public static final String CONDITIONS_OBLIGATOIRES = "CONDITIONS_OBLIGATOIRES";
  public static final String FILIERE_NE_COUVRE_PAS_NIVEAU = "FILIERE_NE_COUVRE_PAS_NIVEAU";
  public static final String SPECIALITE_HORS_FILIERE = "SPECIALITE_HORS_FILIERE";
  public static final String REGLE_NON_MODIFIABLE = "REGLE_NON_MODIFIABLE";
  public static final String REGLE_NON_ACTIVABLE = "REGLE_NON_ACTIVABLE";

  @Column(nullable = false, length = 30)
  private String code;

  @Column(nullable = false, length = 150)
  private String libelle;

  @Column(nullable = false)
  private int version;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutVersion statut;

  @Column(name = "date_effet", nullable = false)
  private LocalDate dateEffet;

  @Column(name = "date_activation")
  private LocalDateTime dateActivation;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 5)
  private OperateurLogique combinaison;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "niveau_id", nullable = false)
  private Niveau niveau;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "filiere_id")
  private Filiere filiere;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "specialite_id")
  private Specialite specialite;

  @OneToMany(mappedBy = "regle", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("ordre")
  @BatchSize(size = 50)
  private List<ConditionRegle> conditions = new ArrayList<>();

  /** Réservé à JPA. */
  protected ReglePassage() {}

  /**
   * Brouillon de la version 1.
   *
   * @throws RegleMetierException {@code FILIERE_NE_COUVRE_PAS_NIVEAU},
   *     {@code SPECIALITE_HORS_FILIERE}, {@code CONDITIONS_OBLIGATOIRES}
   */
  public ReglePassage(String code, String libelle, Niveau niveau, Filiere filiere,
      Specialite specialite, LocalDate dateEffet, OperateurLogique combinaison,
      List<ConditionRegle> conditions) {
    this.version = 1;
    this.statut = StatutVersion.BROUILLON;
    definirPortee(code, niveau, filiere, specialite);
    reviser(libelle, dateEffet, combinaison, conditions);
  }

  /**
   * Remplace le code et la portée d'un brouillon de version 1 : les versions suivantes gardent
   * ceux de la règle.
   */
  public void definirPortee(String code, Niveau niveau, Filiere filiere, Specialite specialite) {
    exigerBrouillon();
    if (version > 1) {
      throw new RegleMetierException(REGLE_NON_MODIFIABLE,
          "Le code et la portée d'une règle ne changent pas d'une version à l'autre.");
    }
    Objects.requireNonNull(niveau, "niveau");
    if (filiere != null && !filiere.couvre(niveau)) {
      throw new RegleMetierException(FILIERE_NE_COUVRE_PAS_NIVEAU, "La filière "
          + filiere.getCode() + " ne couvre pas le niveau " + niveau.getCode() + ".");
    }
    if (specialite != null && (filiere == null
        || !Entites.meme(specialite.getFiliere(), filiere))) {
      throw new RegleMetierException(SPECIALITE_HORS_FILIERE, "La spécialité "
          + specialite.getCode() + " n'appartient pas à la filière de la règle.");
    }
    this.code = Objects.requireNonNull(code, "code");
    this.niveau = niveau;
    this.filiere = filiere;
    this.specialite = specialite;
  }

  /**
   * Remplace le contenu d'un brouillon. Les conditions sont renumérotées dans l'ordre donné ;
   * celles d'un même rang sont modifiées sur place (index unique sur le rang).
   *
   * @throws RegleMetierException {@code REGLE_NON_MODIFIABLE} hors brouillon,
   *     {@code CONDITIONS_OBLIGATOIRES} sans condition
   */
  public void reviser(String libelle, LocalDate dateEffet, OperateurLogique combinaison,
      List<ConditionRegle> nouvelles) {
    exigerBrouillon();
    if (nouvelles == null || nouvelles.isEmpty()) {
      throw new RegleMetierException(CONDITIONS_OBLIGATOIRES,
          "Une règle a au moins une condition.");
    }
    this.libelle = Objects.requireNonNull(libelle, "libelle");
    this.dateEffet = Objects.requireNonNull(dateEffet, "dateEffet");
    this.combinaison = Objects.requireNonNull(combinaison, "combinaison");
    int communes = Math.min(conditions.size(), nouvelles.size());
    for (int i = 0; i < communes; i++) {
      conditions.get(i).reprendre(nouvelles.get(i));
    }
    while (conditions.size() > nouvelles.size()) {
      conditions.removeLast();
    }
    for (int i = communes; i < nouvelles.size(); i++) {
      ConditionRegle condition = nouvelles.get(i);
      condition.rattacherA(this);
      conditions.add(condition);
    }
  }

  /**
   * Brouillon de la version donnée, avec le même code, la même portée et une copie des
   * conditions ; il se révise ensuite.
   */
  public ReglePassage nouvelleVersion(int numero) {
    ReglePassage copie = new ReglePassage();
    copie.version = numero;
    copie.statut = StatutVersion.BROUILLON;
    copie.code = code;
    copie.niveau = niveau;
    copie.filiere = filiere;
    copie.specialite = specialite;
    copie.reviser(libelle, dateEffet, combinaison,
        conditions.stream().map(ConditionRegle::copier).toList());
    return copie;
  }

  /** @throws ConflitException {@code REGLE_NON_ACTIVABLE} hors brouillon */
  public void verifierActivable() {
    if (statut != StatutVersion.BROUILLON) {
      throw new ConflitException(REGLE_NON_ACTIVABLE,
          "Seul un brouillon s'active ; la version " + version + " de " + code + " est "
              + statut.name().toLowerCase() + ".");
    }
  }

  /**
   * Active le brouillon. L'appelant archive d'abord la version active de même portée (une seule
   * par portée, index unique).
   *
   * @throws ConflitException {@code REGLE_NON_ACTIVABLE} hors brouillon
   */
  public void activer(LocalDateTime maintenant) {
    verifierActivable();
    this.statut = StatutVersion.ACTIVE;
    this.dateActivation = maintenant;
  }

  /** Remplacée par une version activée de même portée. */
  public void archiver() {
    this.statut = StatutVersion.ARCHIVEE;
  }

  /**
   * Évalue la règle pour un étudiant (patron Interpréteur, SPEC section 6) : toutes les
   * conditions en ET, ou au moins une en OU.
   */
  public ResultatEvaluation evaluer(ContexteEvaluation ctx) {
    List<ConditionRegle> echecs = conditions.stream().filter(c -> !c.estSatisfaite(ctx)).toList();
    return new ResultatEvaluation(
        combinaison.combiner(conditions.size(), conditions.size() - echecs.size()), echecs);
  }

  /**
   * Règle la plus précise qui couvre un étudiant parmi des règles d'un même niveau (A2) : celle
   * de sa spécialité, sinon de sa filière, sinon du niveau seul. Deux règles candidates n'ont
   * jamais la même portée.
   */
  public static Optional<ReglePassage> plusPrecise(Collection<ReglePassage> candidates,
      Long filiereId, Long specialiteId) {
    return premiere(candidates, r -> specialiteId != null && r.specialite != null
            && specialiteId.equals(r.specialite.getId()))
        .or(() -> premiere(candidates, r -> r.specialite == null && filiereId != null
            && r.filiere != null && filiereId.equals(r.filiere.getId())))
        .or(() -> premiere(candidates, r -> r.filiere == null && r.specialite == null));
  }

  private static Optional<ReglePassage> premiere(Collection<ReglePassage> candidates,
      Predicate<ReglePassage> critere) {
    return candidates.stream().filter(Objects::nonNull).filter(critere).findFirst();
  }

  /** Spécialité 3, filière 2, niveau seul 1 : la plus précise s'applique (A2). */
  public int getPrecision() {
    return specialite != null ? 3 : filiere != null ? 2 : 1;
  }

  /** Même niveau, même filière et même spécialité. */
  public boolean memePortee(ReglePassage autre) {
    return Entites.meme(niveau, autre.niveau) && Entites.meme(filiere, autre.filiere)
        && Entites.meme(specialite, autre.specialite);
  }

  /** Un brouillon se modifie ; une version activée ne change plus (T09). */
  public boolean estModifiable() {
    return statut == StatutVersion.BROUILLON;
  }

  private void exigerBrouillon() {
    if (!estModifiable()) {
      throw new ConflitException(REGLE_NON_MODIFIABLE, "La version " + version + " de " + code
          + " n'est plus un brouillon : créez une nouvelle version.");
    }
  }

  public String getCode() {
    return code;
  }

  public String getLibelle() {
    return libelle;
  }

  public int getVersion() {
    return version;
  }

  public StatutVersion getStatut() {
    return statut;
  }

  public LocalDate getDateEffet() {
    return dateEffet;
  }

  public LocalDateTime getDateActivation() {
    return dateActivation;
  }

  public OperateurLogique getCombinaison() {
    return combinaison;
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

  public List<ConditionRegle> getConditions() {
    return Collections.unmodifiableList(conditions);
  }
}
