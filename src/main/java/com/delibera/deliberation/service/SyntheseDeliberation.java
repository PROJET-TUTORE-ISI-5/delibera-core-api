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
    @Schema(description = "La validation est possible") boolean validable) {

  /** Étudiant signalé. */
  public record Etudiant(Long inscriptionAnnuelleId, Long situationId, String matricule,
      String nom, String prenom) {}
}
