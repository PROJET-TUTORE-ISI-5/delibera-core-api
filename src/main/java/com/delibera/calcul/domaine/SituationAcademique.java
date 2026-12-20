package com.delibera.calcul.domaine;

import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.regles.domaine.ContexteEvaluation;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Situation d'un étudiant pour une délibération (algorithme A4) : résultats des UE, crédits
 * annuels et cumulés, dettes, moyenne. Calculée en mémoire ; l'enregistrement (versions, M7)
 * viendra avec la persistance.
 */
public class SituationAcademique {

  private final InscriptionAnnuelle inscriptionAnnuelle;
  private final List<ResultatUE> resultatsUE;
  private final List<Dette> dettes;
  private final int creditsAnnuels;
  private final int creditsCumules;
  private final BigDecimal moyenne;

  public SituationAcademique(InscriptionAnnuelle inscriptionAnnuelle, List<ResultatUE> resultatsUE,
      List<Dette> dettes, int creditsAnnuels, int creditsCumules, BigDecimal moyenne) {
    this.inscriptionAnnuelle = Objects.requireNonNull(inscriptionAnnuelle, "inscriptionAnnuelle");
    this.resultatsUE = List.copyOf(resultatsUE);
    this.dettes = List.copyOf(dettes);
    this.creditsAnnuels = creditsAnnuels;
    this.creditsCumules = creditsCumules;
    this.moyenne = moyenne;
  }

  /** Valeurs auxquelles s'applique une règle de passage (M4). */
  public ContexteEvaluation versContexte() {
    Map<Long, Integer> dettesParNiveau = new HashMap<>();
    dettes.forEach(d -> dettesParNiveau.merge(d.getNiveauOrigine().getId(), d.getCredits(),
        Integer::sum));
    Set<Long> uesValidees = new HashSet<>();
    resultatsUE.stream().filter(ResultatUE::isValide)
        .forEach(r -> uesValidees.add(r.getMaquetteUE().getUe().getId()));
    return new ContexteEvaluation(creditsAnnuels, creditsCumules, dettesParNiveau, moyenne,
        uesValidees);
  }

  /** Des notes manquent : le dossier est signalé incomplet (CU04). */
  public boolean estIncomplete() {
    return resultatsUE.stream().anyMatch(ResultatUE::estIncomplet);
  }

  /** Crédits dus, toutes dettes confondues. */
  public int getDetteTotale() {
    return dettes.stream().mapToInt(Dette::getCredits).sum();
  }

  public List<ResultatEC> getResultatsEC() {
    return resultatsUE.stream().flatMap(r -> r.getResultatsEC().stream()).toList();
  }

  public InscriptionAnnuelle getInscriptionAnnuelle() {
    return inscriptionAnnuelle;
  }

  public List<ResultatUE> getResultatsUE() {
    return resultatsUE;
  }

  public List<Dette> getDettes() {
    return dettes;
  }

  public int getCreditsAnnuels() {
    return creditsAnnuels;
  }

  public int getCreditsCumules() {
    return creditsCumules;
  }

  public BigDecimal getMoyenne() {
    return moyenne;
  }
}
