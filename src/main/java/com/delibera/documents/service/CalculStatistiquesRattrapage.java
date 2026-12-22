package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation.Resultat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Statistiques « UE et rattrapage » à partir des résultats retenus (décision 0031). */
final class CalculStatistiquesRattrapage {

  private CalculStatistiquesRattrapage() {}

  /**
   * @param filiereId ne garder que les étudiants de cette filière ; toutes si nul
   */
  static StatistiquesRattrapage calculer(List<ResultatsDeliberation> deliberations,
      Long filiereId) {
    boolean provisoire = false;
    int deliberes = 0;
    int auRattrapage = 0;
    int uesPresentees = 0;
    int uesValidees = 0;
    int admisGrace = 0;
    long creditsGagnes = 0;
    int nonRenseignees = 0;
    Map<EtatDecision, Integer> issue = new EnumMap<>(EtatDecision.class);
    List<StatistiquesRattrapage.Niveau> parNiveau = new ArrayList<>();
    Map<Long, CompteurUe> ues = new LinkedHashMap<>();
    for (ResultatsDeliberation d : deliberations) {
      boolean enCours = d.statut() != StatutDeliberation.CLOTUREE;
      provisoire |= enCours;
      int etudiants = 0;
      long avant = 0;
      long apres = 0;
      for (Resultat r : d.resultats()) {
        if (filiereId != null && !filiereId.equals(r.filiereId())) {
          continue;
        }
        deliberes += r.retenu() == EtatDecision.A_DELIBERER ? 0 : 1;
        admisGrace += r.retenu() == EtatDecision.ADMIS_APRES_RATTRAPAGE ? 1 : 0;
        if (r.creditsSessionNormale() == null) {
          nonRenseignees++;
          continue;
        }
        r.ues().forEach(u -> ues.computeIfAbsent(u.maquetteId(), x -> new CompteurUe(u))
            .compter(u));
        if (!auRattrapage(r)) {
          continue;
        }
        etudiants++;
        avant += r.creditsSessionNormale();
        apres += r.creditsAnnuels();
        issue.merge(r.retenu(), 1, Integer::sum);
        for (ResultatsDeliberation.Ue u : r.ues()) {
          if (Boolean.TRUE.equals(u.presenteeRattrapage())) {
            uesPresentees++;
            uesValidees += u.validee() ? 1 : 0;
          }
        }
      }
      auRattrapage += etudiants;
      creditsGagnes += apres - avant;
      parNiveau.add(new StatistiquesRattrapage.Niveau(d.id(), d.annee(), d.niveau(), enCours,
          etudiants, moyenne(avant, etudiants), moyenne(apres, etudiants), seuil(d)));
    }
    List<StatistiquesRattrapage.Ue> lignes = ues.values().stream().map(CompteurUe::ligne)
        .sorted(Comparator.comparing(StatistiquesRattrapage.Ue::tauxSessionNormale,
                Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(StatistiquesRattrapage.Ue::code))
        .toList();
    return new StatistiquesRattrapage(provisoire, deliberes, auRattrapage, uesPresentees,
        uesValidees, admisGrace, moyenne(creditsGagnes, auRattrapage), issue, parNiveau, lignes,
        nonRenseignees);
  }

  private static boolean auRattrapage(Resultat r) {
    return r.ues().stream().anyMatch(u -> Boolean.TRUE.equals(u.presenteeRattrapage()));
  }

  /** Le seuil des crédits annuels s'il est le même pour toutes les règles figées. */
  private static BigDecimal seuil(ResultatsDeliberation d) {
    List<BigDecimal> seuils = d.seuils().stream().map(ResultatsDeliberation.Seuil::seuil)
        .filter(Objects::nonNull).map(BigDecimal::stripTrailingZeros).distinct().toList();
    return seuils.size() == 1 ? d.seuils().getFirst().seuil() : null;
  }

  /** Moyenne à une décimale ; nulle sans effectif. */
  static BigDecimal moyenne(long somme, int effectif) {
    return effectif == 0 ? null : BigDecimal.valueOf(somme)
        .divide(BigDecimal.valueOf(effectif), 1, RoundingMode.HALF_UP);
  }

  /** Compteurs d'une UE (maquette) sur les situations renseignées. */
  private static final class CompteurUe {
    private final ResultatsDeliberation.Ue ue;
    private int inscrits;
    private int presentes;
    private int valideesSessionNormale;
    private int validees;

    CompteurUe(ResultatsDeliberation.Ue ue) {
      this.ue = ue;
    }

    void compter(ResultatsDeliberation.Ue u) {
      inscrits++;
      presentes += Boolean.TRUE.equals(u.presenteeRattrapage()) ? 1 : 0;
      valideesSessionNormale += Boolean.TRUE.equals(u.valideeSessionNormale()) ? 1 : 0;
      validees += u.validee() ? 1 : 0;
    }

    StatistiquesRattrapage.Ue ligne() {
      return new StatistiquesRattrapage.Ue(ue.code(), ue.libelle(), ue.niveau(), ue.credits(),
          inscrits, presentes, CalculStatistiques.taux(valideesSessionNormale, inscrits),
          CalculStatistiques.taux(validees, inscrits));
    }
  }
}
