package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.CasCritiquesService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.service.InscriptionService;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Calcul d'une situation par M6 (A3 à A7), pour la pré-délibération et le recalcul après un
 * relèvement.
 */
@Component
class CalculSituations {

  private final InscriptionService inscriptions;
  private final CalculService calcul;
  private final MoteurReglesService moteur;
  private final CasCritiquesService casCritiques;

  CalculSituations(InscriptionService inscriptions, CalculService calcul,
      MoteurReglesService moteur, CasCritiquesService casCritiques) {
    this.inscriptions = inscriptions;
    this.calcul = calcul;
    this.moteur = moteur;
    this.casCritiques = casCritiques;
  }

  /** Situation (A3, A4), proposition (A5) et, pour un dossier à délibérer, A6 et A7. */
  SituationCalculee calculer(DossierEtudiant dossier, ReglePassage regle, Reglages reglages) {
    SituationAcademique s = calcul.calculerSituation(dossier, reglages, true);
    PropositionDecision p = moteur.proposer(s, regle, dossier, reglages);
    p.conditionDerogee().ifPresent(c -> p.completer(
        casCritiques.optionsRelevement(s, c, dossier, reglages),
        casCritiques.uesPrioritaires(s, c, dossier, reglages)));
    return new SituationCalculee(s, p);
  }

  /**
   * Dossier d'un seul étudiant, avec les notes relevées par le jury (inscription pédagogique →
   * nouvelle note). Les dettes antérieures viennent avec le lot 4.
   */
  DossierEtudiant dossier(InscriptionAnnuelle ia, Map<Long, BigDecimal> relevees) {
    List<InscriptionPedagogique> pedagogiques = inscriptions.pedagogiques(List.of(ia.getId()));
    return new DossierEtudiant(ia, pedagogiques,
        inscriptions.notesActives(pedagogiques.stream().map(InscriptionPedagogique::getId)
            .toList()),
        inscriptions.acquis(List.of(ia.getEtudiant().getId())), List.of(), relevees);
  }
}
