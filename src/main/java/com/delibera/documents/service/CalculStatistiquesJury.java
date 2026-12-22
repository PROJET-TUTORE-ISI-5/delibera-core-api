package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation.Resultat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Statistiques « Décisions du jury » à partir des résultats retenus (décision 0031). */
final class CalculStatistiquesJury {

  private CalculStatistiquesJury() {}

  /**
   * @param filiereId ne garder que les étudiants de cette filière ; toutes si nul
   */
  static StatistiquesJury calculer(List<ResultatsDeliberation> deliberations, Long filiereId) {
    boolean provisoire = false;
    int deliberes = 0;
    int cas = 0;
    int definitives = 0;
    int modifiees = 0;
    int avecRelevement = 0;
    int relevements = 0;
    int releves = 0;
    List<StatistiquesJury.Cas> casParNiveau = new ArrayList<>();
    List<StatistiquesJury.Deliberation> lignes = new ArrayList<>();
    for (ResultatsDeliberation d : deliberations) {
      boolean enCours = d.statut() != StatutDeliberation.CLOTUREE;
      provisoire |= enCours;
      Map<EtatDecision, Integer> repartition = new EnumMap<>(EtatDecision.class);
      int casDeLaDeliberation = 0;
      int admisParLeJury = 0;
      for (Resultat r : d.resultats()) {
        if (filiereId != null && !filiereId.equals(r.filiereId())) {
          continue;
        }
        deliberes += r.retenu() == EtatDecision.A_DELIBERER ? 0 : 1;
        relevements += r.relevements();
        releves += r.relevements() > 0 ? 1 : 0;
        if (r.proposition() == EtatDecision.A_DELIBERER) {
          casDeLaDeliberation++;
          repartition.merge(r.retenu(), 1, Integer::sum);
          admisParLeJury += r.retenu() == EtatDecision.ADMIS ? 1 : 0;
          continue;
        }
        definitives++;
        if (r.retenu() != r.proposition()) {
          modifiees++;
          avecRelevement += r.relevements() > 0 ? 1 : 0;
        }
      }
      cas += casDeLaDeliberation;
      casParNiveau.add(new StatistiquesJury.Cas(d.id(), d.annee(), d.niveau(), enCours,
          repartition));
      lignes.add(new StatistiquesJury.Deliberation(d.id(), d.annee(), d.niveau(), enCours,
          d.president(), d.seuils().stream()
              .map(s -> new StatistiquesJury.Seuil(s.seuil(), s.seuilLimite())).toList(),
          casDeLaDeliberation, admisParLeJury, d.dateCloture()));
    }
    return new StatistiquesJury(provisoire, deliberes, cas, definitives, definitives - modifiees,
        modifiees, avecRelevement, relevements, releves, casParNiveau, lignes);
  }
}
