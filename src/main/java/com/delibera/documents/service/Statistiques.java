package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Statistiques des délibérations (CU10, décision 0028) : aucune donnée nominative.
 *
 * @param provisoire au moins une délibération n'est pas clôturée
 */
@Schema(description = "Statistiques des délibérations, sans donnée nominative")
public record Statistiques(
    @Schema(description = "Au moins une délibération n'est pas clôturée : chiffres provisoires")
        boolean provisoire,
    @Schema(description = "Toutes les délibérations retenues") Ligne synthese,
    @Schema(description = "Une ligne par délibération (année et niveau)") List<Ligne> parNiveau,
    @Schema(description = "Une ligne par délibération et filière") List<Ligne> parFiliere) {

  /**
   * Effectifs d'un ensemble de situations.
   *
   * @param deliberes situations dont le résultat retenu n'est plus « à délibérer »
   * @param admis {@code ADMIS} et {@code ADMIS_APRES_RATTRAPAGE}
   * @param tauxAdmission admis / délibérés, en pourcentage à une décimale ; nul sans délibéré
   */
  public record Ligne(
      @Schema(description = "Nulle pour la synthèse") Long deliberationId,
      String annee,
      String niveau,
      @Schema(description = "Code de la filière ; nul hors de la vue par filière") String filiere,
      @Schema(description = "Délibération non clôturée") boolean provisoire,
      int effectif,
      int deliberes,
      int admis,
      @Schema(example = "72.5") BigDecimal tauxAdmission,
      @Schema(description = "Effectif par résultat retenu") Map<EtatDecision, Integer>
          repartition,
      @Schema(description = "Situations sur lesquelles le jury a statué") int decisionsJury) {}
}
