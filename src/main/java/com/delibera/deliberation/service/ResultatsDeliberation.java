package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import java.util.List;

/**
 * Résultats retenus d'une délibération, pour les statistiques de M8 (décision 0028) : la
 * décision du jury, sinon la proposition, de chaque situation en vigueur.
 */
public record ResultatsDeliberation(Long id, Long cycleId, Long niveauId, String annee,
    String niveau, String niveauLibelle, StatutDeliberation statut, List<Resultat> resultats) {

  /**
   * Résultat retenu d'un étudiant.
   *
   * @param motif motif de la décision du jury ; nul sans décision
   */
  public record Resultat(String matricule, String nom, String prenom, Long filiereId,
      String filiere, EtatDecision proposition, EtatDecision retenu, boolean decisionJury,
      String motif) {}
}
