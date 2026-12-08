package com.delibera.referentiel.service;

import com.delibera.referentiel.service.VuesReferentiel.ClasseVue;
import com.delibera.referentiel.service.VuesReferentiel.DonneesClasse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Classes des années de l'école courante (CU01). Lecture : authentifié ; écriture :
 * {@code REFERENTIEL_GERER}. Chaque changement est journalisé.
 */
public interface ClasseService {

  /** Classes, filtrées par année et par niveau s'ils sont donnés. */
  @PreAuthorize("isAuthenticated()")
  Page<ClasseVue> lister(Long anneeId, Long niveauId, Pageable page);

  @PreAuthorize("isAuthenticated()")
  ClasseVue lire(Long classeId);

  /**
   * @throws com.delibera.commun.erreur.ConflitException {@code LIBELLE_CLASSE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_MODIFIABLE},
   *     {@code FILIERE_NE_COUVRE_PAS_NIVEAU}, {@code SPECIALITE_HORS_FILIERE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ClasseVue creer(DonneesClasse donnees);

  /** Remplace la classe ; son année ne change pas ({@code anneeId} est ignoré). */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ClasseVue modifier(Long classeId, DonneesClasse donnees);
}
