package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * EC enseigné dans une {@link MaquetteUE}, avec ses crédits et ses types d'évaluation. Son libellé
 * est celui de l'EC. Créé et modifié par sa maquette.
 */
@Entity
@Table(name = "enseignement")
public class Enseignement extends EntiteEcole {

  public static final String CREDITS_INVALIDES = "CREDITS_INVALIDES";
  public static final String TYPES_EVALUATION_OBLIGATOIRES = "TYPES_EVALUATION_OBLIGATOIRES";
  public static final String LIBELLE_EVALUATION_EN_DOUBLE = "LIBELLE_EVALUATION_EN_DOUBLE";
  public static final String POURCENTAGE_INVALIDE = "POURCENTAGE_INVALIDE";
  public static final String POURCENTAGES_INVALIDES = "POURCENTAGES_INVALIDES";

  private static final BigDecimal CENT = BigDecimal.valueOf(100);

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "maquette_ue_id", nullable = false, updatable = false)
  private MaquetteUE maquetteUE;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ec_id", nullable = false, updatable = false)
  private EC ec;

  @Column(nullable = false)
  private int credits;

  @OneToMany(mappedBy = "enseignement", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("id")
  private List<TypeEvaluation> typesEvaluation = new ArrayList<>();

  /** Réservé à JPA. */
  protected Enseignement() {}

  Enseignement(MaquetteUE maquetteUE, EC ec) {
    this.maquetteUE = maquetteUE;
    this.ec = ec;
  }

  /**
   * Fixe les crédits et remplace les types d'évaluation. Un type de même libellé est conservé et
   * mis à jour, pour garder son identifiant.
   *
   * @throws RegleMetierException {@code CREDITS_INVALIDES}, {@code TYPES_EVALUATION_OBLIGATOIRES},
   *     {@code LIBELLE_EVALUATION_EN_DOUBLE}, {@code POURCENTAGE_INVALIDE} ou
   *     {@code POURCENTAGES_INVALIDES} (CC, TP et SN ne totalisent pas 100)
   */
  void definir(int credits, List<DefinitionTypeEvaluation> types) {
    if (credits <= 0) {
      throw new RegleMetierException(CREDITS_INVALIDES, "Les crédits de l'EC " + ec.getCodeEC()
          + " doivent être positifs.");
    }
    exigerTypes(types);
    this.credits = credits;
    Map<String, TypeEvaluation> existants = typesEvaluation.stream()
        .collect(Collectors.toMap(TypeEvaluation::getLibelle, Function.identity()));
    List<TypeEvaluation> nouveaux = new ArrayList<>();
    for (DefinitionTypeEvaluation definition : types) {
      TypeEvaluation type = existants.getOrDefault(definition.libelle(),
          new TypeEvaluation(this, definition.libelle()));
      type.definir(definition.nature(), definition.pourcentage());
      nouveaux.add(type);
    }
    typesEvaluation.retainAll(nouveaux);
    nouveaux.stream().filter(t -> !typesEvaluation.contains(t)).forEach(typesEvaluation::add);
  }

  private void exigerTypes(List<DefinitionTypeEvaluation> types) {
    if (types == null || types.isEmpty()) {
      throw new RegleMetierException(TYPES_EVALUATION_OBLIGATOIRES, "L'EC " + ec.getCodeEC()
          + " prévoit au moins un type d'évaluation.");
    }
    var libelles = new HashSet<String>();
    BigDecimal total = BigDecimal.ZERO;
    for (DefinitionTypeEvaluation type : types) {
      if (!libelles.add(type.libelle())) {
        throw new RegleMetierException(LIBELLE_EVALUATION_EN_DOUBLE, "L'EC " + ec.getCodeEC()
            + " a deux évaluations « " + type.libelle() + " ».");
      }
      if (type.pourcentage().signum() <= 0 || type.pourcentage().compareTo(CENT) > 0) {
        throw new RegleMetierException(POURCENTAGE_INVALIDE,
            "Un pourcentage est compris entre 0 (exclu) et 100.");
      }
      if (type.nature() != NatureEvaluation.RAT) {
        total = total.add(type.pourcentage());
      }
    }
    if (total.compareTo(CENT) != 0) {
      throw new RegleMetierException(POURCENTAGES_INVALIDES, "Les évaluations CC, TP et SN de l'EC "
          + ec.getCodeEC() + " totalisent " + total.stripTrailingZeros().toPlainString()
          + " % au lieu de 100 %.");
    }
  }

  /** Libellé de l'EC enseigné. */
  public String getLibelle() {
    return ec.getLibelle();
  }

  public MaquetteUE getMaquetteUE() {
    return maquetteUE;
  }

  public EC getEc() {
    return ec;
  }

  public int getCredits() {
    return credits;
  }

  public List<TypeEvaluation> getTypesEvaluation() {
    return Collections.unmodifiableList(typesEvaluation);
  }
}
