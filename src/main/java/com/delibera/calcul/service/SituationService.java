package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.PropositionDecision;
import com.delibera.calcul.domaine.SituationAcademique;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Enregistrement et lecture des situations calculées (décision 0014). Appelé par M7 seul, qui
 * contrôle l'accès et journalise : aucune vérification de permission ici.
 */
public interface SituationService {

  /**
   * Enregistre une situation calculée et sa proposition (options et UE prioritaires comprises) :
   * version 1, ou version suivante de la situation en vigueur, qui ne l'est plus et reste
   * consultable.
   *
   * @param deliberationId délibération (M7)
   */
  SituationAcademique enregistrer(Long deliberationId, SituationAcademique situation,
      PropositionDecision proposition);

  /**
   * Enregistre un lot de situations (pré-délibération par lots de 50, A1) : une seule lecture
   * des versions en vigueur du lot, puis le même traitement que {@link #enregistrer}.
   *
   * @return les situations enregistrées, dans l'ordre du lot
   * @throws IllegalArgumentException si deux situations du lot portent sur la même inscription
   */
  List<SituationAcademique> enregistrerTout(Long deliberationId, List<SituationCalculee> lot);

  /** Situation en vigueur d'une inscription annuelle pour une délibération. */
  Optional<SituationAcademique> enVigueur(Long deliberationId, Long inscriptionAnnuelleId);

  /** Situations en vigueur d'une délibération. */
  List<SituationAcademique> enVigueur(Long deliberationId);

  /** Toutes les versions d'une inscription annuelle pour une délibération, de la première. */
  List<SituationAcademique> versions(Long deliberationId, Long inscriptionAnnuelleId);

  /** Une situation, en vigueur ou non (M7, dossier d'un étudiant). */
  Optional<SituationAcademique> parId(Long situationId);

  /** Situation d'une proposition (M7, décision du jury). */
  Optional<SituationAcademique> deLaProposition(Long propositionId);

  /** Situation d'un résultat d'EC (M7, relèvement). */
  Optional<SituationAcademique> duResultatEC(Long resultatEcId);

  /**
   * Dettes des situations en vigueur de ces étudiants dans ces délibérations (M7 : dettes
   * antérieures, lues dans les délibérations clôturées des années précédentes).
   */
  List<Dette> dettesEnVigueur(Collection<Long> deliberationIds, Collection<Long> etudiantIds);

  /**
   * Délibérations, parmi celles-ci, où chacun de ces étudiants a une situation en vigueur
   * (étudiant → délibérations).
   */
  Map<Long, Set<Long>> deliberationsDesEtudiants(Collection<Long> deliberationIds,
      Collection<Long> etudiantIds);

  /**
   * Situations en vigueur de ces étudiants dans ces délibérations (étudiant → délibération →
   * situation), pour la recherche globale.
   */
  Map<Long, Map<Long, Long>> situationsDesEtudiants(Collection<Long> deliberationIds,
      Collection<Long> etudiantIds);
}
