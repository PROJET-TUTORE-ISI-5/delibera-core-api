package com.delibera.referentiel.service;

import com.delibera.referentiel.domaine.Niveau;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Gestion des niveaux de l'école courante et de leur chaîne de niveaux suivants (CU01, BF02).
 * Lecture : tout utilisateur authentifié ; écriture : {@code REFERENTIEL_GERER} (décision 0002).
 */
public interface NiveauService {

  /** Niveaux de l'école courante, éventuellement limités à un cycle. */
  @PreAuthorize("isAuthenticated()")
  Page<Niveau> lister(Long cycleId, Pageable page);

  /**
   * Niveau de l'école courante, avec son cycle et son niveau suivant.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException s'il n'existe pas dans
   *     l'école
   */
  @PreAuthorize("isAuthenticated()")
  Niveau lire(Long niveauId);

  /**
   * Crée un niveau dans l'école courante.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException cycle ou niveau suivant
   *     inconnu dans l'école
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_NIVEAU_DEJA_UTILISE},
   *     {@code NIVEAU_DEJA_PRECEDE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  Niveau creer(DonneesNiveau donnees);

  /**
   * Remplace les informations d'un niveau, niveau suivant compris.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException niveau, cycle ou niveau
   *     suivant inconnu dans l'école
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_NIVEAU_DEJA_UTILISE},
   *     {@code NIVEAU_DEJA_PRECEDE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code CHAINE_NIVEAUX_EN_BOUCLE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  Niveau modifier(Long niveauId, DonneesNiveau donnees);
}
