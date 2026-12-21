package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.CalculService;
import com.delibera.calcul.service.CasCritiquesService;
import com.delibera.calcul.service.DossierEtudiant;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationCalculee;
import com.delibera.calcul.service.SituationService;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.service.InscriptionService;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.ReglePassage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Objects;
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
  private final DeliberationRepository deliberations;
  private final SituationService situations;
  private final CalculService calcul;
  private final MoteurReglesService moteur;
  private final CasCritiquesService casCritiques;

  CalculSituations(InscriptionService inscriptions, DeliberationRepository deliberations,
      SituationService situations, CalculService calcul, MoteurReglesService moteur,
      CasCritiquesService casCritiques) {
    this.inscriptions = inscriptions;
    this.deliberations = deliberations;
    this.situations = situations;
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
   * nouvelle note) et ses dettes antérieures.
   */
  DossierEtudiant dossier(Deliberation deliberation, InscriptionAnnuelle ia,
      Map<Long, BigDecimal> relevees) {
    List<InscriptionPedagogique> pedagogiques = inscriptions.pedagogiques(List.of(ia.getId()));
    Long etudiant = ia.getEtudiant().getId();
    return new DossierEtudiant(ia, pedagogiques,
        inscriptions.notesActives(pedagogiques.stream().map(InscriptionPedagogique::getId)
            .toList()),
        anterieurs(deliberation, inscriptions.acquis(List.of(etudiant))),
        dettesAnterieures(deliberation, List.of(etudiant)).getOrDefault(etudiant, List.of()),
        relevees);
  }

  /**
   * Acquis à prendre en compte : tous, sauf ceux accordés par cette délibération à une clôture
   * précédente. Recalculée après réouverture, la délibération les accorde de nouveau (ou non) :
   * ils ne sont pas des acquis antérieurs (décision 0023).
   */
  static List<AcquisEC> anterieurs(Deliberation deliberation, List<AcquisEC> acquis) {
    return acquis.stream()
        .filter(a -> !Objects.equals(a.getDeliberationId(), deliberation.getId())).toList();
  }

  /**
   * Dettes ouvertes de chaque étudiant : celles de sa situation en vigueur dans la plus récente
   * délibération clôturée d'une année antérieure (A1, décision 0022).
   */
  Map<Long, List<Dette>> dettesAnterieures(Deliberation deliberation,
      Collection<Long> etudiantIds) {
    Map<Long, LocalDate> debuts = new HashMap<>();
    deliberations.clotureesAvant(deliberation.getAnnee().getDateDebut())
        .forEach(x -> debuts.put(x.getId(), x.getAnnee().getDateDebut()));
    Map<Long, List<Dette>> parEtudiant = new HashMap<>();
    Map<Long, LocalDate> plusRecente = new HashMap<>();
    for (Dette dette : situations.dettesEnVigueur(debuts.keySet(), etudiantIds)) {
      Long etudiant = dette.getSituation().getInscriptionAnnuelle().getEtudiant().getId();
      LocalDate debut = debuts.get(dette.getSituation().getDeliberationId());
      LocalDate retenue = plusRecente.get(etudiant);
      if (retenue == null || debut.isAfter(retenue)) {
        plusRecente.put(etudiant, debut);
        parEtudiant.put(etudiant, new ArrayList<>());
      }
      if (debut.equals(plusRecente.get(etudiant))) {
        parEtudiant.get(etudiant).add(dette);
      }
    }
    return parEtudiant;
  }
}
