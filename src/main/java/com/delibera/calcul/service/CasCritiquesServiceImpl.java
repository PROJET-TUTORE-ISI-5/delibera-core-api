package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Classement;
import com.delibera.calcul.domaine.OptionRelevement;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.domaine.UEPrioritaire;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.VariableRegle;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Implémentation de {@link CasCritiquesService}. Sans état ni dépôt. */
@Service
class CasCritiquesServiceImpl implements CasCritiquesService {

  private static final Set<VariableRegle> CREDITS =
      Set.of(VariableRegle.CREDITS_ANNUELS, VariableRegle.CREDITS_CUMULES);

  private final CalculService calcul;

  CasCritiquesServiceImpl(CalculService calcul) {
    this.calcul = calcul;
  }

  @Override
  public List<OptionRelevement> optionsRelevement(SituationAcademique s,
      ConditionRegle condition, DossierEtudiant dossier, Reglages p) {
    exigerCredits(condition);
    Set<Long> acquis = dossier.ecsAcquis();
    List<OptionRelevement> options = new ArrayList<>();
    for (ResultatEC rec : s.getResultatsEC()) {
      if (!candidat(rec, s, acquis)) {
        continue;
      }
      List<BigDecimal> cibles = new ArrayList<>(List.of(p.noteValidation()));
      if (rec.isEliminatoire()) {
        cibles.add(p.noteEliminatoire()); // seulement lever l'élimination
      }
      for (BigDecimal cible : cibles) {
        if (cible.compareTo(rec.noteRetenue()) <= 0) {
          continue;
        }
        // Situation recalculée avec la note relevée : en mémoire, non enregistrée
        SituationAcademique copie = calcul.calculerSituation(dossier.avecNoteRelevee(
            rec.getInscriptionPedagogique().getId(), cible), p, true);
        if (condition.estSatisfaite(copie.versContexte())) {
          options.add(new OptionRelevement(rec, rec.noteRetenue(), cible,
              cible.subtract(rec.noteRetenue()),
              condition.valeurObservee(copie.versContexte()).intValue(), 0));
        }
      }
    }
    options.sort(Comparator.comparing(OptionRelevement::pointsAjoutes)
        .thenComparing(OptionRelevement::creditsObtenus, Comparator.reverseOrder())
        .thenComparing(o -> o.resultatEC().getEc().getCodeEC()));
    return Classement.options(options);
  }

  @Override
  public List<UEPrioritaire> uesPrioritaires(SituationAcademique s, ConditionRegle condition,
      DossierEtudiant dossier, Reglages p) {
    exigerCredits(condition);
    int manque = condition.getValeur()
        .subtract(condition.valeurObservee(s.versContexte()))
        .setScale(0, RoundingMode.CEILING).intValue();
    if (manque <= 0) {
      return List.of();
    }
    Set<Long> acquis = dossier.ecsAcquis();
    List<Candidate> candidates = new ArrayList<>();
    for (ResultatUE ue : s.getResultatsUE()) {
      // UE incomplètes écartées : aucun écart mesurable (décision 0016)
      if (ue.isValide() || ue.getMoyenne() == null || !duNiveau(ue, s)) {
        continue;
      }
      int apport = ue.getResultatsEC().stream()
          .filter(r -> r.getCreditsAcquis() == 0 && !acquis.contains(r.getEc().getId()))
          .mapToInt(ResultatEC::getCredits).sum();
      if (apport > 0) {
        candidates.add(new Candidate(ue, apport,
            p.noteValidation().subtract(ue.getMoyenne()).max(BigDecimal.ZERO)));
      }
    }
    candidates.sort(Comparator.comparing(Candidate::ecart)
        .thenComparing(c -> c.ue().getMaquetteUE().getUe().getCodeUE()));
    Recherche recherche = new Recherche(candidates, manque);
    recherche.explorer(0, new ArrayList<>(), 0);
    if (recherche.meilleure == null) {
      return List.of();
    }
    List<UEPrioritaire> resultat = new ArrayList<>();
    for (Candidate c : recherche.meilleure) { // déjà dans l'ordre d'écart croissant
      resultat.add(new UEPrioritaire(c.ue(), c.apport(), c.ecart(), resultat.size() + 1));
    }
    return List.copyOf(resultat);
  }

  /** EC de l'année, du niveau de l'étudiant, non validé, ni acquis, ni incomplet. */
  private static boolean candidat(ResultatEC rec, SituationAcademique s, Set<Long> acquis) {
    return !rec.estIncomplet() && !rec.isValide() && rec.getCreditsAcquis() == 0
        && !acquis.contains(rec.getEc().getId())
        && Objects.equals(rec.getNiveau().getId(), s.getInscriptionAnnuelle().getNiveau().getId());
  }

  private static boolean duNiveau(ResultatUE ue, SituationAcademique s) {
    return Objects.equals(ue.getMaquetteUE().getNiveau().getId(),
        s.getInscriptionAnnuelle().getNiveau().getId());
  }

  private static void exigerCredits(ConditionRegle condition) {
    if (!CREDITS.contains(condition.getVariable())) {
      throw new IllegalArgumentException(
          "A6 et A7 visent une condition de crédits, pas " + condition.getVariable());
    }
  }

  private record Candidate(ResultatUE ue, int apport, BigDecimal ecart) {}

  /** Séparation et évaluation (A7) : le moins d'UE possible, puis le plus petit écart total. */
  private static final class Recherche {
    private final List<Candidate> candidates;
    private final int manque;
    private List<Candidate> meilleure;

    Recherche(List<Candidate> candidates, int manque) {
      this.candidates = candidates;
      this.manque = manque;
    }

    void explorer(int i, List<Candidate> choix, int somme) {
      if (somme >= manque) {
        if (meilleure == null || choix.size() < meilleure.size()
            || (choix.size() == meilleure.size()
                && ecartTotal(choix).compareTo(ecartTotal(meilleure)) < 0)) {
          meilleure = List.copyOf(choix);
        }
        return;
      }
      if (i == candidates.size() || (meilleure != null && choix.size() >= meilleure.size())) {
        return;
      }
      choix.add(candidates.get(i));
      explorer(i + 1, choix, somme + candidates.get(i).apport());
      choix.removeLast();
      explorer(i + 1, choix, somme);
    }

    private static BigDecimal ecartTotal(List<Candidate> choix) {
      return choix.stream().map(Candidate::ecart).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
  }
}
