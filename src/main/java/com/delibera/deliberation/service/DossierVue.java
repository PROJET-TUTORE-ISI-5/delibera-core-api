package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Dossier d'un étudiant dans une délibération : une version de sa situation (CU05, CU06). */
@Schema(description = "Dossier d'un étudiant : version de situation, résultats, options, "
    + "décision, relèvements et versions")
public record DossierVue(
    Long deliberationId,
    @Schema(description = "Situation de cette version, avec sa proposition") SituationVue
        situation,
    @Schema(description = "Cette version est celle en vigueur") boolean enVigueur,
    LocalDateTime dateCalcul,
    List<UEVue> ues,
    List<DetteVue> dettes,
    @Schema(description = "Options de relèvement classées (A6), pour un dossier à délibérer")
        List<OptionVue> options,
    @Schema(description = "UE prioritaires classées (A7)") List<UEPrioritaireVue>
        uesPrioritaires,
    @Schema(description = "Décision du jury sur cette version ; nulle sinon") DecisionVue
        decision,
    @Schema(description = "Relèvements de l'étudiant dans la délibération, du plus ancien au "
        + "plus récent") List<RelevementVue> relevements,
    @Schema(description = "Toutes les versions de la situation") List<VersionVue> versions) {

  /** Résultat d'une UE et de ses EC. */
  public record UEVue(Long maquetteUeId, String code, String libelle, int credits,
      BigDecimal moyenne, boolean complete, boolean valide, int creditsAcquis,
      List<ECVue> ecs) {}

  /** Résultat d'un EC ; {@code resultatEcId} sert au relèvement. */
  public record ECVue(Long resultatEcId, String code, String libelle, int credits,
      BigDecimal noteEC, BigDecimal noteRelevee, BigDecimal noteRetenue, boolean valide,
      boolean eliminatoire, boolean incomplet, int creditsAcquis) {}

  /** EC dû. */
  public record DetteVue(String ec, int credits, String niveauOrigine, String anneeOrigine) {}

  /** Option de relèvement (A6). */
  public record OptionVue(Long resultatEcId, String ec, BigDecimal noteActuelle,
      BigDecimal noteCible, BigDecimal pointsAjoutes, int creditsObtenus, int rang) {}

  /** UE prioritaire (A7) ; {@code maquetteUeId} sert à SOUS_CONDITION. */
  public record UEPrioritaireVue(Long maquetteUeId, String ue, int creditsApportes,
      BigDecimal ecart, int rang) {}

  /** Décision du jury. */
  public record DecisionVue(Long id, EtatDecision etat, String motif, Long auteurId,
      String auteur, LocalDateTime dateDecision, List<String> uesExigees, boolean change) {}

  /** Relèvement d'une note. */
  public record RelevementVue(String ec, BigDecimal ancienneValeur, BigDecimal nouvelleValeur,
      String motif, String auteur, LocalDateTime dateRelevement) {}

  /** Version de la situation. */
  public record VersionVue(Long situationId, int numero, boolean enVigueur,
      LocalDateTime dateCalcul, EtatDecision etatPropose, int creditsAnnuels) {}
}
