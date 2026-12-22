package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Statistiques « Décisions du jury » (CU10, décision 0031) : aucune donnée nominative. Une
 * proposition est définitive si elle n'est pas « à délibérer » ; elle est modifiée si le jury a
 * retenu un autre résultat, confirmée sinon.
 *
 * @param provisoire au moins une délibération n'est pas clôturée
 */
@Schema(description = "Statistiques des décisions du jury, sans donnée nominative")
public record StatistiquesJury(
    boolean provisoire,
    int deliberes,
    @Schema(description = "Propositions « à délibérer »") int casADeliberer,
    int propositionsDefinitives,
    int propositionsConfirmees,
    int propositionsModifiees,
    @Schema(description = "Propositions modifiées d'étudiants dont une note d'EC a été relevée")
        int modifieesAvecRelevement,
    @Schema(description = "Notes d'EC relevées par le jury") int relevements,
    @Schema(description = "Étudiants dont au moins une note a été relevée") int etudiantsReleves,
    @Schema(description = "Une ligne par délibération : résultat retenu des cas à délibérer")
        List<Cas> casParNiveau,
    @Schema(description = "Une ligne par délibération : seuils et cas examinés")
        List<Deliberation> deliberations) {

  public record Cas(Long deliberationId, String annee, String niveau, boolean provisoire,
      @Schema(description = "Résultat retenu ; « à délibérer » tant que le jury n'a pas statué")
          Map<EtatDecision, Integer> repartition) {}

  /**
   * @param seuils seuils des crédits annuels des règles figées
   * @param admisParLeJury cas à délibérer admis par le jury
   */
  public record Deliberation(Long deliberationId, String annee, String niveau,
      boolean provisoire, String president, List<Seuil> seuils, int casExamines,
      int admisParLeJury, LocalDateTime dateCloture) {}

  public record Seuil(@Schema(example = "45") BigDecimal seuil,
      @Schema(example = "42") BigDecimal seuilLimite) {}
}
