package com.delibera.referentiel.service;

import com.delibera.referentiel.domaine.Cycle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Gestion des cycles de l'école courante (CU01, BF02). Lecture : tout utilisateur authentifié ;
 * écriture : {@code REFERENTIEL_GERER} (décision 0002).
 */
public interface CycleService {

  /** Cycles de l'école courante. */
  @PreAuthorize("isAuthenticated()")
  Page<Cycle> lister(Pageable page);

  /**
   * Cycle de l'école courante.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException s'il n'existe pas dans
   *     l'école
   */
  @PreAuthorize("isAuthenticated()")
  Cycle lire(Long cycleId);

  /**
   * Crée un cycle dans l'école courante.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_CYCLE_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  Cycle creer(String code, String libelle);

  /**
   * Remplace le code et le libellé d'un cycle.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException s'il n'existe pas dans
   *     l'école
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_CYCLE_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  Cycle modifier(Long cycleId, String code, String libelle);
}
