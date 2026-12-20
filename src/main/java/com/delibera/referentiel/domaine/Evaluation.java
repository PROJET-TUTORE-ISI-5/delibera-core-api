package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Épreuve d'un type d'évaluation dans une session de l'année (SPEC M3, section 5 ; décision
 * 0010). Les notes (M5) s'y rattachent. Unique par type d'évaluation, session et libellé.
 */
@Entity
@Table(name = "evaluation")
public class Evaluation extends EntiteEcole {

  public static final int LONGUEUR_LIBELLE = 100;
  public static final String EVALUATION_INCOHERENTE = "EVALUATION_INCOHERENTE";

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "type_evaluation_id", nullable = false, updatable = false)
  private TypeEvaluation typeEvaluation;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_evaluation_id", nullable = false, updatable = false)
  private SessionEvaluation sessionEvaluation;

  @Column(nullable = false, length = LONGUEUR_LIBELLE, updatable = false)
  private String libelle;

  @Column(name = "date_evaluation")
  private LocalDate dateEvaluation;

  /** Réservé à JPA. */
  protected Evaluation() {}

  /**
   * @throws RegleMetierException {@code EVALUATION_INCOHERENTE} (invariant
   *     {@code sessionCoherente})
   */
  public Evaluation(TypeEvaluation typeEvaluation, SessionEvaluation session, String libelle,
      LocalDate dateEvaluation) {
    if (!sessionCoherente(typeEvaluation, session)) {
      throw new RegleMetierException(EVALUATION_INCOHERENTE, "L'évaluation "
          + typeEvaluation.getNature() + " ne peut pas relever de la session "
          + session.getType() + " de cette année.");
    }
    this.typeEvaluation = typeEvaluation;
    this.sessionEvaluation = session;
    this.libelle = Objects.requireNonNull(libelle, "libelle").strip();
    this.dateEvaluation = dateEvaluation;
  }

  /**
   * Invariant {@code sessionCoherente} : session de l'année de la maquette, et rattrapage si et
   * seulement si l'évaluation est de nature {@code RAT}.
   */
  public static boolean sessionCoherente(TypeEvaluation type, SessionEvaluation session) {
    Objects.requireNonNull(type, "typeEvaluation");
    Objects.requireNonNull(session, "session");
    Long anneeMaquette = type.getEnseignement().getMaquetteUE().getSemestre()
        .getAnneeAcademique().getId();
    return Objects.equals(anneeMaquette, session.getAnneeAcademique().getId())
        && type.estRattrapage() == (session.getType() == TypeSession.RATTRAPAGE);
  }

  public TypeEvaluation getTypeEvaluation() {
    return typeEvaluation;
  }

  public SessionEvaluation getSessionEvaluation() {
    return sessionEvaluation;
  }

  public String getLibelle() {
    return libelle;
  }

  public LocalDate getDateEvaluation() {
    return dateEvaluation;
  }
}
