package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.service.DonneesPV;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Listes par décision d'une délibération clôturée (CU09, décision 0026), tirées des résultats
 * retenus de {@link DonneesPV}, déjà par ordre alphabétique (nom, puis prénom). La liste des
 * admis réunit {@code ADMIS} et {@code ADMIS_APRES_RATTRAPAGE} ; elle ne signale jamais une
 * décision du jury (décision 0025).
 */
final class ListesParDecision {

  /** Une liste : son état, son titre et ses lignes. */
  record Liste(EtatDecision etat, String titre, List<Ligne> lignes) {}

  /** Une ligne : rang dans la liste, étudiant, crédits validés de l'année, observation. */
  record Ligne(int numero, String matricule, String nom, String prenom, int credits,
      String observation) {}

  /** Listes publiées, dans l'ordre des documents. */
  static final List<EtatDecision> ETATS = List.of(EtatDecision.ADMIS,
      EtatDecision.SOUS_CONDITION, EtatDecision.AJOURNE, EtatDecision.BLOQUE_POUR_DETTE);

  private static final Map<EtatDecision, String> TITRES = Map.of(
      EtatDecision.ADMIS, "Liste des admis",
      EtatDecision.SOUS_CONDITION, "Liste des admis sous condition",
      EtatDecision.AJOURNE, "Liste des ajournés",
      EtatDecision.BLOQUE_POUR_DETTE, "Liste des bloqués pour dette");

  private ListesParDecision() {}

  /** Liste où figure un résultat retenu ; {@code null} pour un dossier encore à délibérer. */
  static EtatDecision liste(EtatDecision resultat) {
    return switch (resultat) {
      case ADMIS, ADMIS_APRES_RATTRAPAGE -> EtatDecision.ADMIS;
      case SOUS_CONDITION, AJOURNE, BLOQUE_POUR_DETTE -> resultat;
      case A_DELIBERER -> null;
    };
  }

  /**
   * Listes demandées.
   *
   * @param etats listes voulues, parmi {@link #ETATS}, dans cet ordre
   */
  static List<Liste> construire(DonneesPV donnees, Set<EtatDecision> etats) {
    Map<String, List<String>> uesExigees = new HashMap<>();
    donnees.decisions().forEach(d -> uesExigees.put(d.matricule(), d.uesExigees()));
    List<Liste> listes = new ArrayList<>();
    for (EtatDecision etat : ETATS) {
      if (!etats.contains(etat)) {
        continue;
      }
      List<Ligne> lignes = new ArrayList<>();
      for (DonneesPV.Resultat r : donnees.resultats()) {
        if (liste(r.resultat()) == etat) {
          lignes.add(new Ligne(lignes.size() + 1, r.matricule(), r.nom(), r.prenom(),
              r.creditsAnnuels(), observation(r, uesExigees.get(r.matricule()))));
        }
      }
      listes.add(new Liste(etat, TITRES.get(etat), lignes));
    }
    return listes;
  }

  private static String observation(DonneesPV.Resultat r, List<String> uesExigees) {
    if (r.resultat() == EtatDecision.ADMIS_APRES_RATTRAPAGE) {
      return "Après rattrapage";
    }
    if (r.resultat() == EtatDecision.SOUS_CONDITION && uesExigees != null
        && !uesExigees.isEmpty()) {
      return "UE exigées : " + String.join(", ", uesExigees);
    }
    return "";
  }
}
