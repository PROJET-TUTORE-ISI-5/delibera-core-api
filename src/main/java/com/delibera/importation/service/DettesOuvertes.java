package com.delibera.importation.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/**
 * Port vers les dettes ouvertes des étudiants, implémenté par M7 (M5 ne dépend pas de M7) :
 * l'import des inscriptions de motif {@code DETTE} y rattache chaque reprise à sa dette
 * (décision 0024).
 */
public interface DettesOuvertes {

  /**
   * Dettes ouvertes de ces étudiants pour une année : celles de leur situation en vigueur dans la
   * plus récente délibération clôturée d'une année antérieure.
   *
   * @param debutAnnee début de l'année de l'inscription
   * @return par étudiant ; absent s'il n'a aucune délibération clôturée antérieure
   */
  Map<Long, DettesEtudiant> ouvertes(LocalDate debutAnnee, Collection<Long> etudiantIds);

  /**
   * Dettes d'un étudiant qui a un historique dans Delibera.
   *
   * @param detteParEc identifiant de la dette, par identifiant d'EC
   */
  record DettesEtudiant(Map<Long, Long> detteParEc) {

    public DettesEtudiant {
      detteParEc = Map.copyOf(detteParEc);
    }
  }
}
