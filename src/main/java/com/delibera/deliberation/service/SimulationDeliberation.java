package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Simulation des seuils de la règle de passage pendant la séance (décision 0047) : propositions
 * actuelles et simulées, sans rien enregistrer.
 */
@Schema(description = "Effet de seuils simulés sur les propositions (décision 0047)")
public record SimulationDeliberation(
    @Schema(description = "Délibération", example = "12") Long deliberationId,
    @Schema(description = "Règles figées et leurs conditions, aux seuils réels")
    List<RegleSimulable> regles,
    @Schema(description = "Propositions actuelles, par état") Map<EtatDecision, Integer> avant,
    @Schema(description = "Propositions simulées, par état") Map<EtatDecision, Integer> apres,
    @Schema(description = "Étudiants dont la proposition change, par nom")
    List<Changement> changements) {

  /** Règle figée par la délibération, dont les seuils se simulent. */
  @Schema(description = "Règle figée dont les seuils se simulent")
  public record RegleSimulable(
      @Schema(description = "Code", example = "ING1-TC") String code,
      @Schema(description = "Version", example = "2") int version,
      @Schema(description = "Combinaison des conditions", example = "ET") String combinaison,
      @Schema(description = "Conditions, dans l'ordre") List<ConditionSimulable> conditions) {}

  /** Condition d'une règle figée, à ses seuils réels. */
  @Schema(description = "Condition d'une règle figée")
  public record ConditionSimulable(
      @Schema(description = "Identifiant, à reprendre dans les seuils simulés", example = "31")
      Long id,
      @Schema(description = "Variable", example = "CREDITS_ANNUELS") String variable,
      @Schema(description = "UE ou niveau visé", example = "UE11") String cible,
      @Schema(description = "Opérateur", example = ">=") String operateur,
      @Schema(description = "Valeur", example = "45") BigDecimal valeur,
      @Schema(description = "Seuil limite", example = "42") BigDecimal seuilLimite,
      @Schema(description = "Dérogeable : seule une condition dérogeable a un seuil limite")
      boolean derogeable) {}

  /** Seuil simulé d'une condition d'une règle figée par la délibération. */
  @Schema(description = "Seuil simulé d'une condition")
  public record Seuil(
      @Schema(description = "Condition (règle figée par la délibération)", example = "31")
      Long conditionId,
      @Schema(description = "Valeur simulée de la condition", example = "42") BigDecimal valeur,
      @Schema(description = "Seuil limite simulé ; absent : pas de marge", example = "40")
      BigDecimal seuilLimite) {}

  /** Étudiant dont la proposition change. */
  @Schema(description = "Étudiant dont la proposition change")
  public record Changement(
      @Schema(description = "Situation", example = "501") Long situationId,
      @Schema(description = "Inscription annuelle", example = "88") Long inscriptionAnnuelleId,
      @Schema(description = "Matricule", example = "ETU-0001") String matricule,
      @Schema(description = "Nom", example = "FICTIF") String nom,
      @Schema(description = "Prénom", example = "Exemple") String prenom,
      @Schema(description = "Proposition actuelle") EtatDecision avant,
      @Schema(description = "Proposition simulée") EtatDecision apres,
      @Schema(description = "Décision du jury déjà prise, inchangée par la simulation")
      EtatDecision decisionJury) {}
}
