package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/** Synthèse affichée avant la validation (CU08). */
@Schema(description = "Synthèse d'une délibération avant sa validation")
public record SyntheseDeliberation(
    Long deliberationId,
    StatutDeliberation statut,
    @Schema(description = "Inscrits de l'année et du niveau") int inscrits,
    @Schema(description = "Situations en vigueur") int situations,
    @Schema(description = "Nombre d'étudiants par résultat retenu (décision, sinon proposition)")
        Map<EtatDecision, Integer> parResultat,
    @Schema(description = "Décisions du jury sur les versions en vigueur") int decisionsJury,
    @Schema(description = "Relèvements de notes") int relevements,
    @Schema(description = "Dossiers à délibérer sans décision : bloquent la validation")
        List<Etudiant> enAttente,
    @Schema(description = "Inscrits sans situation (aucune règle, ou inscrits après la "
        + "pré-délibération) : bloquent la validation (décision 0022)") List<Etudiant>
        sansSituation,
    @Schema(description = "La validation est possible") boolean validable,
    @Schema(description = "Délibération clôturée du même niveau l'année précédente, pour "
        + "comparer la répartition (décision 0047) ; absente s'il n'y en a pas, et hors de la "
        + "synthèse elle-même (rapport de clôture)") AnneePrecedente anneePrecedente) {

  /** Répartition des résultats retenus de la délibération clôturée N-1 du même niveau. */
  @Schema(description = "Délibération clôturée N-1 du même niveau")
  public record AnneePrecedente(
      @Schema(description = "Délibération N-1", example = "7") Long deliberationId,
      @Schema(description = "Année N-1", example = "2025-2026") String anneeCode,
      @Schema(description = "Situations en vigueur") int situations,
      @Schema(description = "Nombre d'étudiants par résultat retenu")
          Map<EtatDecision, Integer> parResultat) {}

  /** Étudiant signalé. */
  public record Etudiant(Long inscriptionAnnuelleId, Long situationId, String matricule,
      String nom, String prenom) {}
}
