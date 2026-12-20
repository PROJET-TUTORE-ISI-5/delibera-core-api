package com.delibera.calcul.service;

import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.Reglages;

/**
 * Évaluation de la règle de passage et proposition de décision (algorithme A5). Calcul en
 * mémoire, sans dépôt ni contrôle d'accès.
 */
public interface MoteurReglesService {

  /**
   * Propose un état pour une situation calculée avec le rattrapage.
   *
   * @param r règle applicable, dans la version figée par la délibération
   * @param dossier données de l'étudiant, pour le second calcul sans rattrapage (non enregistré)
   * @param p paramètres figés par la délibération
   */
  PropositionDecision proposer(SituationAcademique s, ReglePassage r, DossierEtudiant dossier,
      Reglages p);
}
