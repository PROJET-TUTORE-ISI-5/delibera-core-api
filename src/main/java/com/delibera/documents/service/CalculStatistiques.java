package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Statistiques à partir des résultats retenus (décision 0028), sans recalcul. Le taux d'admission
 * rapporte les admis ({@code ADMIS}, {@code ADMIS_APRES_RATTRAPAGE}) aux délibérés (résultat
 * retenu autre que {@code A_DELIBERER}).
 */
final class CalculStatistiques {

  private CalculStatistiques() {}

  /**
   * @param filiereId ne garder que les étudiants de cette filière ; toutes si nul
   */
  static Statistiques calculer(List<ResultatsDeliberation> deliberations, Long filiereId) {
    List<Statistiques.Ligne> parNiveau = new ArrayList<>();
    List<Statistiques.Ligne> parFiliere = new ArrayList<>();
    List<ResultatsDeliberation.Resultat> tous = new ArrayList<>();
    boolean provisoire = false;
    for (ResultatsDeliberation d : deliberations) {
      List<ResultatsDeliberation.Resultat> retenus = d.resultats().stream()
          .filter(r -> filiereId == null || filiereId.equals(r.filiereId())).toList();
      boolean enCours = d.statut() != StatutDeliberation.CLOTUREE;
      provisoire |= enCours;
      tous.addAll(retenus);
      parNiveau.add(ligne(d, null, enCours, retenus));
      Map<String, List<ResultatsDeliberation.Resultat>> filieres = new TreeMap<>();
      retenus.forEach(r -> filieres.computeIfAbsent(Objects.requireNonNullElse(r.filiere(),
          ""), f -> new ArrayList<>()).add(r));
      filieres.forEach((f, liste) -> parFiliere.add(ligne(d, f.isEmpty() ? null : f, enCours,
          liste)));
    }
    return new Statistiques(provisoire, ligne(null, null, provisoire, tous), parNiveau,
        parFiliere);
  }

  private static Statistiques.Ligne ligne(ResultatsDeliberation d, String filiere,
      boolean provisoire, Collection<ResultatsDeliberation.Resultat> resultats) {
    Map<EtatDecision, Integer> repartition = new EnumMap<>(EtatDecision.class);
    int decisions = 0;
    for (ResultatsDeliberation.Resultat r : resultats) {
      repartition.merge(r.retenu(), 1, Integer::sum);
      decisions += r.decisionJury() ? 1 : 0;
    }
    int effectif = resultats.size();
    int deliberes = effectif - repartition.getOrDefault(EtatDecision.A_DELIBERER, 0);
    int admis = repartition.getOrDefault(EtatDecision.ADMIS, 0)
        + repartition.getOrDefault(EtatDecision.ADMIS_APRES_RATTRAPAGE, 0);
    return new Statistiques.Ligne(d == null ? null : d.id(), d == null ? null : d.annee(),
        d == null ? null : d.niveau(), filiere, provisoire, effectif, deliberes, admis,
        taux(admis, deliberes), repartition, decisions);
  }

  static BigDecimal taux(int admis, int deliberes) {
    return deliberes == 0 ? null : BigDecimal.valueOf(admis * 100L)
        .divide(BigDecimal.valueOf(deliberes), 1, RoundingMode.HALF_UP);
  }
}
