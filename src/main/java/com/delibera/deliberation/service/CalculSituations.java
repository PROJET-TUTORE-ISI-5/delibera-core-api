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
import java.util.Set;
import java.util.Comparator;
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
  private final PresomptionCredits presomption;

  CalculSituations(InscriptionService inscriptions, DeliberationRepository deliberations,
      SituationService situations, CalculService calcul, MoteurReglesService moteur,
      CasCritiquesService casCritiques, PresomptionCredits presomption) {
    this.presomption = presomption;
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
    calcul.completerSessionNormale(s, dossier, reglages);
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
    List<AcquisEC> acquis = anterieurs(deliberation, inscriptions.acquis(List.of(etudiant)));
    PresomptionCredits.Contexte contexte = presomption.contexte(deliberation,
        deliberation.getParametres() == null ? null : deliberation.getParametres().getReglages());
    List<Dette> dettes = dettesAnterieures(deliberation, List.of(etudiant))
        .getOrDefault(etudiant, List.of());
    return new DossierEtudiant(ia, pedagogiques,
        inscriptions.notesActives(pedagogiques.stream().map(InscriptionPedagogique::getId)
            .toList()),
        acquis, dettes, relevees,
        PresomptionCredits.calculer(contexte, ia, pedagogiques, acquis, dettes));
  }

  /** Contexte de la présomption de crédits pour toute une délibération (décision 0040). */
  PresomptionCredits.Contexte presomption(Deliberation deliberation, Reglages reglages) {
    return presomption.contexte(deliberation, reglages);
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
    Map<Long, List<Dette>> parEtudiant = new HashMap<>();
    anterieures(deliberation.getAnnee().getDateDebut(), etudiantIds)
        .forEach((etudiant, h) -> parEtudiant.put(etudiant, h.dettes()));
    return parEtudiant;
  }

  /** Historique d'un étudiant : sa dernière délibération clôturée antérieure et ses dettes. */
  record Historique(Long deliberationId, List<Dette> dettes) {}

  /**
   * Pour chaque étudiant qui a une situation en vigueur dans une délibération clôturée d'une
   * année commençant avant {@code debutAnnee} : la plus récente, et ses dettes (décision 0024 :
   * une délibération sans dette compte aussi, ses dettes remboursées ne reviennent pas).
   */
  Map<Long, Historique> anterieures(LocalDate debutAnnee, Collection<Long> etudiantIds) {
    Map<Long, LocalDate> debuts = new HashMap<>();
    deliberations.clotureesAvant(debutAnnee)
        .forEach(x -> debuts.put(x.getId(), x.getAnnee().getDateDebut()));
    Map<Long, Long> derniere = new HashMap<>();
    situations.deliberationsDesEtudiants(debuts.keySet(), etudiantIds)
        .forEach((etudiant, ids) -> ids.stream()
            .max(Comparator.comparing((Long id) -> debuts.get(id)).thenComparing(id -> id))
            .ifPresent(id -> derniere.put(etudiant, id)));
    Map<Long, Historique> parEtudiant = new HashMap<>();
    derniere.forEach((etudiant, id) -> parEtudiant.put(etudiant,
        new Historique(id, new ArrayList<>())));
    for (Dette dette : situations.dettesEnVigueur(Set.copyOf(derniere.values()),
        derniere.keySet())) {
      Long etudiant = dette.getSituation().getInscriptionAnnuelle().getEtudiant().getId();
      Historique h = parEtudiant.get(etudiant);
      if (h != null && h.deliberationId().equals(dette.getSituation().getDeliberationId())) {
        h.dettes().add(dette);
      }
    }
    return parEtudiant;
  }
}
