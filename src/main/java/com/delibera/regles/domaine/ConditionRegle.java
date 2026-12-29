package com.delibera.regles.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.UE;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Condition d'une règle de passage (CU02) : variable, opérateur et valeur, niveau ou UE visés,
 * dérogeable ou non, et seuil limite d'une condition dérogeable (fourni par le président du
 * jury). Les contrôles de cohérence sont faits à la construction (SPEC, section 7).
 */
@Entity
@Table(name = "condition_regle")
public class ConditionRegle extends EntiteEcole {

  public static final String CONDITION_INCOMPLETE = "CONDITION_INCOMPLETE";
  public static final String SEUIL_LIMITE_SANS_DEROGATION = "SEUIL_LIMITE_SANS_DEROGATION";
  public static final String SEUIL_LIMITE_INVALIDE = "SEUIL_LIMITE_INVALIDE";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "regle_passage_id", nullable = false, updatable = false)
  private ReglePassage regle;

  @Column(nullable = false)
  private int ordre;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private VariableRegle variable;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private OperateurComparaison operateur;

  @Column(nullable = false, precision = 8, scale = 2)
  private BigDecimal valeur;

  @Column(nullable = false)
  private boolean derogeable;

  @Column(name = "seuil_limite", precision = 8, scale = 2)
  private BigDecimal seuilLimite;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "niveau_id")
  private Niveau niveau;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "ue_id")
  private UE ue;

  /** Réservé à JPA. */
  protected ConditionRegle() {}

  /**
   * @param niveau niveau visé, pour {@code DETTE_NIVEAU} seulement
   * @param ue UE visée, pour {@code UE_VALIDEE} seulement
   * @throws RegleMetierException {@code CONDITION_INCOMPLETE},
   *     {@code SEUIL_LIMITE_SANS_DEROGATION},
   *     {@code SEUIL_LIMITE_INVALIDE}
   */
  public ConditionRegle(int ordre, VariableRegle variable, OperateurComparaison operateur,
      BigDecimal valeur, boolean derogeable, BigDecimal seuilLimite, Niveau niveau, UE ue) {
    String rang = "Condition " + ordre;
    if (variable == null || operateur == null || valeur == null) {
      throw new RegleMetierException(CONDITION_INCOMPLETE,
          rang + " incomplète : variable, opérateur et valeur sont obligatoires.");
    }
    if (variable.exigeNiveau() != (niveau != null)) {
      throw new RegleMetierException(CONDITION_INCOMPLETE, variable.exigeNiveau()
          ? rang + " incomplète : choisissez le niveau visé."
          : rang + " : seule une condition de dette désigne un niveau.");
    }
    if (variable.exigeUe() != (ue != null)) {
      throw new RegleMetierException(CONDITION_INCOMPLETE, variable.exigeUe()
          ? rang + " incomplète : choisissez l'UE concernée."
          : rang + " : seule une condition d'UE validée désigne une UE.");
    }
    if (seuilLimite != null && !derogeable) {
      throw new RegleMetierException(SEUIL_LIMITE_SANS_DEROGATION,
          rang + " : seule une condition dérogeable a un seuil limite.");
    }
    if (seuilLimite != null && operateur == OperateurComparaison.DIFFERENT) {
      throw new RegleMetierException(SEUIL_LIMITE_INVALIDE, rang + " : une condition « != » "
          + "n'a pas de marge, donc pas de seuil limite (décision 0043).");
    }
    if (seuilLimite != null && !operateur.seuilLimiteCoherent(valeur, seuilLimite)) {
      throw new RegleMetierException(SEUIL_LIMITE_INVALIDE, rang + " : le seuil limite ("
          + seuilLimite.toPlainString() + ") ne doit pas atteindre la valeur de la condition ("
          + operateur.getSymbole() + " " + valeur.toPlainString() + ").");
    }
    this.ordre = ordre;
    this.variable = variable;
    this.operateur = operateur;
    this.valeur = valeur;
    this.derogeable = derogeable;
    this.seuilLimite = seuilLimite;
    this.niveau = niveau;
    this.ue = ue;
  }

  void rattacherA(ReglePassage regle) {
    this.regle = Objects.requireNonNull(regle, "regle");
  }

  /** Reprend le contenu d'une autre condition, au même rang (modification d'un brouillon). */
  void reprendre(ConditionRegle autre) {
    this.variable = autre.variable;
    this.operateur = autre.operateur;
    this.valeur = autre.valeur;
    this.derogeable = autre.derogeable;
    this.seuilLimite = autre.seuilLimite;
    this.niveau = autre.niveau;
    this.ue = autre.ue;
  }

  /** Copie détachée, pour une nouvelle version de la règle. */
  ConditionRegle copier() {
    return new ConditionRegle(ordre, variable, operateur, valeur, derogeable, seuilLimite, niveau,
        ue);
  }

  /**
   * Copie détachée à ces seuils, pour une simulation (décision 0047) : contrôlée comme une saisie
   * ({@code SEUIL_LIMITE_INVALIDE}, {@code SEUIL_LIMITE_SANS_DEROGATION}), jamais enregistrée.
   */
  public ConditionRegle avecSeuils(BigDecimal nouvelleValeur, BigDecimal nouveauSeuilLimite) {
    return new ConditionRegle(ordre, variable, operateur, nouvelleValeur, derogeable,
        nouveauSeuilLimite, niveau, ue);
  }

  /** Valeur de la variable pour l'étudiant. */
  public BigDecimal valeurObservee(ContexteEvaluation ctx) {
    return ctx.valeurDe(variable, Entites.id(niveau), Entites.id(ue));
  }

  /** {@code valeurObservee <opérateur> valeur}. */
  public boolean estSatisfaite(ContexteEvaluation ctx) {
    return operateur.evaluer(valeurObservee(ctx), valeur);
  }

  /**
   * L'échec reste dans la marge du jury. Faux pour une condition non dérogeable ou sans seuil
   * limite (aucune marge, T02).
   *
   * <ul>
   *   <li>{@code >=}, {@code >}, {@code <=}, {@code <} : l'opérateur appliqué au seuil limite au
   *       lieu de la valeur ;
   *   <li>{@code =} : le sens vient du seuil limite (décision 0043) — en dessous de la valeur,
   *       marge si {@code observée >= seuil limite} ; au-dessus, si {@code observée <= seuil
   *       limite} ;
   *   <li>{@code !=} : jamais de marge.
   * </ul>
   */
  public boolean atteintSeuilLimite(ContexteEvaluation ctx) {
    if (!derogeable || seuilLimite == null) {
      return false;
    }
    BigDecimal observee = valeurObservee(ctx);
    return switch (operateur) {
      case EGAL -> OperateurComparaison.evaluerVers(observee, seuilLimite,
          seuilLimite.compareTo(valeur) < 0 ? OperateurComparaison.SUP_EGAL
              : OperateurComparaison.INF_EGAL);
      case DIFFERENT -> false;
      default -> operateur.evaluer(observee, seuilLimite);
    };
  }

  public ReglePassage getRegle() {
    return regle;
  }

  public int getOrdre() {
    return ordre;
  }

  public VariableRegle getVariable() {
    return variable;
  }

  public OperateurComparaison getOperateur() {
    return operateur;
  }

  public BigDecimal getValeur() {
    return valeur;
  }

  public boolean isDerogeable() {
    return derogeable;
  }

  public BigDecimal getSeuilLimite() {
    return seuilLimite;
  }

  public Niveau getNiveau() {
    return niveau;
  }

  public UE getUe() {
    return ue;
  }
}
