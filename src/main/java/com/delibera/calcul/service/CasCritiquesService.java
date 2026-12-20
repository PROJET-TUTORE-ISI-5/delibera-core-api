package com.delibera.calcul.service;

import com.delibera.calcul.domaine.OptionRelevement;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.calcul.domaine.UEPrioritaire;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.Reglages;
import java.util.List;

/**
 * Aide au jury pour un dossier à délibérer (algorithmes A6 et A7). Calcul en mémoire, sans dépôt
 * ni contrôle d'accès.
 */
public interface CasCritiquesService {

  /**
   * Relèvements d'une seule note qui suffisent à satisfaire la condition, classés par points
   * ajoutés croissants puis crédits obtenus décroissants. Vide si aucun ne suffit seul.
   *
   * @param condition condition de crédits dérogée ({@code PropositionDecision.conditionDerogee})
   * @param dossier données de l'étudiant, pour recalculer la situation après relèvement
   * @throws IllegalArgumentException si la condition ne porte pas sur des crédits
   */
  List<OptionRelevement> optionsRelevement(SituationAcademique s, ConditionRegle condition,
      DossierEtudiant dossier, Reglages p);

  /**
   * Plus petite composition d'UE non validées du niveau qui comblerait le manque de crédits, à
   * égalité celle dont l'écart total à la note de validation est le plus petit. Vide si aucune
   * ne suffit ou si rien ne manque.
   *
   * @throws IllegalArgumentException si la condition ne porte pas sur des crédits
   */
  List<UEPrioritaire> uesPrioritaires(SituationAcademique s, ConditionRegle condition,
      DossierEtudiant dossier, Reglages p);
}
