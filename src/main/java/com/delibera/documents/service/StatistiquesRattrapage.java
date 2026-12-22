package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Statistiques « UE et rattrapage » (CU10, décision 0031) : aucune donnée nominative. Un étudiant
 * est « au rattrapage » si une UE de sa situation a une note de rattrapage retenue.
 *
 * @param provisoire au moins une délibération n'est pas clôturée
 * @param situationsNonRenseignees situations calculées avant la décision 0031 : sans avant/après,
 *     elles ne comptent ni dans les étudiants au rattrapage ni dans les taux de session normale
 */
@Schema(description = "Statistiques des UE et du rattrapage, sans donnée nominative")
public record StatistiquesRattrapage(
    boolean provisoire,
    @Schema(description = "Situations dont le résultat retenu n'est plus « à délibérer »")
        int deliberes,
    int etudiantsAuRattrapage,
    @Schema(description = "UE présentées au rattrapage (une par étudiant et par UE)")
        int uesPresentees,
    @Schema(description = "UE présentées au rattrapage et validées après le rattrapage")
        int uesValidees,
    @Schema(description = "Résultat retenu ADMIS_APRES_RATTRAPAGE") int admisGraceAuRattrapage,
    @Schema(description = "Crédits annuels gagnés en moyenne par étudiant au rattrapage, à une "
        + "décimale ; nul sans étudiant au rattrapage", example = "5.7")
        BigDecimal creditsGagnesMoyenne,
    @Schema(description = "Résultat retenu des étudiants au rattrapage")
        Map<EtatDecision, Integer> issue,
    @Schema(description = "Une ligne par délibération") List<Niveau> parNiveau,
    @Schema(description = "Une ligne par UE, du plus faible taux de validation en session "
        + "normale au plus fort") List<Ue> ues,
    int situationsNonRenseignees) {

  /**
   * Crédits annuels moyens des étudiants au rattrapage d'une délibération.
   *
   * @param seuil seuil des crédits annuels s'il est le même pour toutes les règles ; nul sinon
   */
  public record Niveau(Long deliberationId, String annee, String niveau, boolean provisoire,
      int etudiantsAuRattrapage,
      @Schema(example = "38.4") BigDecimal creditsAvant,
      @Schema(example = "44.9") BigDecimal creditsApres,
      @Schema(example = "45") BigDecimal seuil) {}

  /**
   * Une UE (maquette) : taux en pourcentage à une décimale, nuls sans inscrit renseigné.
   *
   * @param inscrits situations renseignées qui comptent cette UE
   */
  public record Ue(String code, String libelle, String niveau, int credits, int inscrits,
      int presentesAuRattrapage,
      @Schema(example = "58.4") BigDecimal tauxSessionNormale,
      @Schema(example = "81.6") BigDecimal tauxFinal) {}
}
