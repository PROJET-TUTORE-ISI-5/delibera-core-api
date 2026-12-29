package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.service.MoteurReglesService;
import com.delibera.calcul.service.SituationService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.domaine.DecisionJury;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.repository.DecisionJuryRepository;
import com.delibera.deliberation.repository.DeliberationRepository;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation de {@link SimulationService} : la règle figée de chaque situation, avec les
 * seuils simulés, est réévaluée en mémoire sur la situation enregistrée.
 */
@Service
@Transactional(readOnly = true)
class SimulationServiceImpl implements SimulationService {

  static final String CONDITION_INCONNUE = "CONDITION_INCONNUE";

  private static final Set<StatutDeliberation> EN_SEANCE =
      Set.of(StatutDeliberation.EN_SEANCE, StatutDeliberation.ROUVERTE);

  private final DeliberationRepository deliberations;
  private final SituationService situations;
  private final DecisionJuryRepository decisions;
  private final MoteurReglesService moteur;
  private final ControleAccesService acces;

  SimulationServiceImpl(DeliberationRepository deliberations, SituationService situations,
      DecisionJuryRepository decisions, MoteurReglesService moteur, ControleAccesService acces) {
    this.deliberations = deliberations;
    this.situations = situations;
    this.decisions = decisions;
    this.moteur = moteur;
    this.acces = acces;
  }

  @Override
  public SimulationDeliberation simuler(Long deliberationId,
      List<SimulationDeliberation.Seuil> seuils) {
    Deliberation deliberation = deliberations.trouver(deliberationId)
        .orElseThrow(() -> new RessourceIntrouvableException("Délibération", deliberationId));
    acces.verifier(DossierServiceImpl.DOSSIER_CONSULTER, Cible.deliberation(null,
        deliberation.getNiveau().getCycle().getId(), deliberation.getNiveau().getId(),
        deliberation.getId()));
    if (!EN_SEANCE.contains(deliberation.getStatut())) {
      throw new RegleMetierException(Deliberation.TRANSITION_INTERDITE,
          "La simulation se fait pendant la séance.");
    }
    Map<Long, List<ConditionRegle>> simulees = conditionsSimulees(deliberation, seuils);

    List<SituationAcademique> enVigueur = situations.enVigueur(deliberation.getId());
    Map<Long, DecisionJury> parProposition = enVigueur.isEmpty() ? Map.of()
        : decisions.findByPropositionIdIn(enVigueur.stream()
            .map(s -> s.getProposition().getId()).toList()).stream()
            .collect(Collectors.toMap(x -> x.getProposition().getId(), Function.identity()));
    Map<EtatDecision, Integer> avant = new EnumMap<>(EtatDecision.class);
    Map<EtatDecision, Integer> apres = new EnumMap<>(EtatDecision.class);
    List<SimulationDeliberation.Changement> changements = new ArrayList<>();
    for (SituationAcademique s : enVigueur) {
      EtatDecision actuel = s.getProposition().getEtatPropose();
      ReglePassage regle = s.getProposition().getRegle();
      EtatDecision simule = regle == null ? actuel
          : moteur.simuler(s, regle.getCombinaison(),
              simulees.getOrDefault(regle.getId(), regle.getConditions()));
      avant.merge(actuel, 1, Integer::sum);
      apres.merge(simule, 1, Integer::sum);
      if (simule != actuel) {
        Etudiant e = s.getInscriptionAnnuelle().getEtudiant();
        DecisionJury decision = parProposition.get(s.getProposition().getId());
        changements.add(new SimulationDeliberation.Changement(s.getId(),
            s.getInscriptionAnnuelle().getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
            actuel, simule, decision == null ? null : decision.getEtat()));
      }
    }
    changements.sort(Comparator.comparing(SimulationDeliberation.Changement::nom,
            String.CASE_INSENSITIVE_ORDER)
        .thenComparing(SimulationDeliberation.Changement::prenom, String.CASE_INSENSITIVE_ORDER)
        .thenComparing(SimulationDeliberation.Changement::matricule));
    List<SimulationDeliberation.RegleSimulable> regles = deliberation.getRegles().stream()
        .map(r -> new SimulationDeliberation.RegleSimulable(r.getCode(), r.getVersion(),
            r.getCombinaison().name(), r.getConditions().stream()
                .map(c -> new SimulationDeliberation.ConditionSimulable(c.getId(),
                    c.getVariable().name(), c.getUe() != null ? c.getUe().getCodeUE()
                        : c.getNiveau() != null ? c.getNiveau().getCode() : null,
                    c.getOperateur().getSymbole(), c.getValeur(), c.getSeuilLimite(),
                    c.isDerogeable()))
                .toList()))
        .toList();
    return new SimulationDeliberation(deliberation.getId(), regles, avant, apres, changements);
  }

  /**
   * Conditions de chaque règle figée, les seuils simulés remplaçant les leurs.
   *
   * @throws RegleMetierException {@code CONDITION_INCONNUE} pour une condition hors de ces règles
   */
  private static Map<Long, List<ConditionRegle>> conditionsSimulees(Deliberation deliberation,
      List<SimulationDeliberation.Seuil> seuils) {
    Map<Long, SimulationDeliberation.Seuil> parCondition = new HashMap<>();
    for (SimulationDeliberation.Seuil seuil : seuils == null
        ? List.<SimulationDeliberation.Seuil>of() : seuils) {
      parCondition.put(seuil.conditionId(), seuil);
    }
    Map<Long, List<ConditionRegle>> resultat = new HashMap<>();
    int trouvees = 0;
    for (ReglePassage regle : deliberation.getRegles()) {
      List<ConditionRegle> conditions = new ArrayList<>();
      for (ConditionRegle c : regle.getConditions()) {
        SimulationDeliberation.Seuil seuil = parCondition.get(c.getId());
        if (seuil == null) {
          conditions.add(c);
        } else {
          trouvees++;
          conditions.add(c.avecSeuils(seuil.valeur(), seuil.seuilLimite()));
        }
      }
      resultat.put(regle.getId(), conditions);
    }
    if (trouvees != parCondition.size()) {
      throw new RegleMetierException(CONDITION_INCONNUE, "Une condition simulée n'appartient "
          + "pas aux règles figées par cette délibération.");
    }
    return resultat;
  }
}
