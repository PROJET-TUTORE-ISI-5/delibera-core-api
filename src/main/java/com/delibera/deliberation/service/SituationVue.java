package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.deliberation.domaine.DecisionJury;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Situation en vigueur d'un étudiant, avec sa proposition (liste de CU04). */
@Schema(description = "Situation en vigueur d'un étudiant")
public record SituationVue(
    Long id,
    Long propositionId,
    Long inscriptionAnnuelleId,
    String matricule,
    String nom,
    String prenom,
    String filiere,
    @Schema(description = "Version de la situation (1, 2…)") int version,
    int creditsAnnuels,
    int creditsCumules,
    @Schema(description = "Part des crédits cumulés réputée acquise, sans acquis enregistré "
        + "(décision 0040)", example = "0") int creditsReputes,
    int detteTotale,
    BigDecimal moyenne,
    @Schema(description = "Des notes manquent") boolean incomplete,
    EtatDecision etatPropose,
    String explication,
    @Schema(description = "Code de la règle appliquée") String regle,
    int regleVersion,
    @Schema(description = "Décision du jury sur cette version ; nulle s'il n'a pas statué")
        EtatDecision etatDecide,
    @Schema(description = "Résultat retenu : la décision du jury, sinon la proposition "
        + "(décision 0019)") EtatDecision etatRetenu,
    @Schema(description = "Verrou de la situation, à renvoyer pour statuer ou relever")
        int verrou) {

  static SituationVue de(SituationAcademique s, DecisionJury decision) {
    var ia = s.getInscriptionAnnuelle();
    var p = s.getProposition();
    EtatDecision decide = decision == null ? null : decision.getEtat();
    return new SituationVue(s.getId(), p.getId(), ia.getId(), ia.getEtudiant().getMatricule(),
        ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
        ia.getFiliere() == null ? null : ia.getFiliere().getCode(), s.getNumeroVersion(),
        s.getCreditsAnnuels(), s.getCreditsCumules(), s.getCreditsReputes(), s.getDetteTotale(), s.getMoyenne(),
        s.estIncomplete(), p.getEtatPropose(), p.getExplication(), p.getRegle().getCode(),
        p.getRegle().getVersion(), decide, decide == null ? p.getEtatPropose() : decide,
        s.getVerrou());
  }
}
