package com.delibera.securite.service;

import com.delibera.securite.domaine.QualiteJury;
import java.util.List;
import java.util.Optional;

/**
 * Appartenance d'un utilisateur au jury d'une délibération, pour l'algorithme A8. Implémentée par
 * M7, qui compose les jurys (CU17) : M1 ne dépend ainsi pas de M7.
 */
public interface AppartenanceJury {

  /** Qualité de l'utilisateur dans le jury de cette délibération ; vide s'il n'en est pas. */
  Optional<QualiteJury> qualite(Long utilisateurId, Long deliberationId);

  /**
   * Jurys où l'utilisateur est désigné, clôturés compris (ses droits de jury y restent : publier,
   * autoriser une réouverture), les plus récents d'abord.
   */
  default List<DesignationJury> designations(Long utilisateurId) {
    return List.of();
  }
}
