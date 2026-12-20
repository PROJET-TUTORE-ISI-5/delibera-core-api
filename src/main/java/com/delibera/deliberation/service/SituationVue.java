package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Situation en vigueur d'un étudiant, avec sa proposition (liste de CU04). */
@Schema(description = "Situation en vigueur d'un étudiant")
public record SituationVue(
    Long id,
    Long inscriptionAnnuelleId,
    String matricule,
    String nom,
    String prenom,
    String filiere,
    @Schema(description = "Version de la situation (1, 2…)") int version,
    int creditsAnnuels,
    int creditsCumules,
    int detteTotale,
    BigDecimal moyenne,
    @Schema(description = "Des notes manquent") boolean incomplete,
    EtatDecision etatPropose,
    String explication,
    @Schema(description = "Code de la règle appliquée") String regle,
    int regleVersion) {

  static SituationVue de(SituationAcademique s) {
    var ia = s.getInscriptionAnnuelle();
    var p = s.getProposition();
    return new SituationVue(s.getId(), ia.getId(), ia.getEtudiant().getMatricule(),
        ia.getEtudiant().getNom(), ia.getEtudiant().getPrenom(),
        ia.getFiliere() == null ? null : ia.getFiliere().getCode(), s.getNumeroVersion(),
        s.getCreditsAnnuels(), s.getCreditsCumules(), s.getDetteTotale(), s.getMoyenne(),
        s.estIncomplete(), p.getEtatPropose(), p.getExplication(), p.getRegle().getCode(),
        p.getRegle().getVersion());
  }
}
