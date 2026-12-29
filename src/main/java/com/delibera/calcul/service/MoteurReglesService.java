package com.delibera.calcul.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.Reglages;
import java.util.List;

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

  /**
   * État proposé si la règle avait ces conditions (simulation, décision 0047) : même algorithme
   * que {@link #proposer}, sur une situation déjà calculée, sans recalcul des notes. Admis ou
   * admis après rattrapage se départagent sur le contexte de session normale retenu par la
   * situation ; s'il manque, l'état admis actuel de la proposition est gardé.
   */
  EtatDecision simuler(SituationAcademique s, OperateurLogique combinaison,
      List<ConditionRegle> conditions);
}
