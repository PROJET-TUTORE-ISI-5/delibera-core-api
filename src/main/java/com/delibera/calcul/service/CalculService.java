package com.delibera.calcul.service;

import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.regles.domaine.Reglages;
import java.math.BigDecimal;
import java.util.List;

/**
 * Notes d'EC, résultats d'UE, crédits et dettes (algorithmes A3 et A4). Calcul en mémoire, sans
 * dépôt ni contrôle d'accès : M7 charge les données, vérifie l'utilisateur et enregistre.
 */
public interface CalculService {

  /**
   * Situation d'un étudiant (A4).
   *
   * @param p paramètres figés par la délibération
   * @param avecRattrapage tenir compte des notes de rattrapage
   */
  SituationAcademique calculerSituation(DossierEtudiant dossier, Reglages p,
      boolean avecRattrapage);

  /**
   * Retient dans la situation, avant son enregistrement, ce qu'elle aurait été sans les notes de
   * rattrapage (décision 0031) : un second calcul, seulement si une note de rattrapage compte.
   *
   * @param s situation calculée avec le rattrapage, pour ce dossier et ces paramètres
   */
  void completerSessionNormale(SituationAcademique s, DossierEtudiant dossier, Reglages p);

  /**
   * Note d'un EC (A3).
   *
   * @param notes notes actives de l'inscription pédagogique
   * @param noteRelevee note relevée par le jury, ou {@code null}
   */
  ResultatEC calculerNoteEC(InscriptionPedagogique ip, List<Note> notes, BigDecimal noteRelevee,
      Reglages p, boolean avecRattrapage);

  /**
   * Résultat d'une UE (A4).
   *
   * @param complete l'étudiant suit tous les enseignements de l'UE
   */
  ResultatUE calculerResultatUE(MaquetteUE m, List<ResultatEC> ecs, Reglages p,
      boolean complete);
}
