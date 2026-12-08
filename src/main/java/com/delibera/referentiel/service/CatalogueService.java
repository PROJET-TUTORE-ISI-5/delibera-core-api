package com.delibera.referentiel.service;

import com.delibera.referentiel.service.VuesReferentiel.ElementCatalogueVue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Catalogue des UE et des EC de l'école courante (CU01, BF03). Lecture : authentifié ; écriture :
 * {@code REFERENTIEL_GERER}. Chaque changement est journalisé.
 */
public interface CatalogueService {

  @PreAuthorize("isAuthenticated()")
  Page<ElementCatalogueVue> listerUes(Pageable page);

  @PreAuthorize("isAuthenticated()")
  ElementCatalogueVue lireUe(Long ueId);

  /** @throws com.delibera.commun.erreur.ConflitException {@code CODE_UE_DEJA_UTILISE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ElementCatalogueVue creerUe(String codeUE, String libelle);

  /** @throws com.delibera.commun.erreur.ConflitException {@code CODE_UE_DEJA_UTILISE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ElementCatalogueVue modifierUe(Long ueId, String codeUE, String libelle);

  @PreAuthorize("isAuthenticated()")
  Page<ElementCatalogueVue> listerEcs(Pageable page);

  @PreAuthorize("isAuthenticated()")
  ElementCatalogueVue lireEc(Long ecId);

  /** @throws com.delibera.commun.erreur.ConflitException {@code CODE_EC_DEJA_UTILISE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ElementCatalogueVue creerEc(String codeEC, String libelle);

  /** @throws com.delibera.commun.erreur.ConflitException {@code CODE_EC_DEJA_UTILISE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  ElementCatalogueVue modifierEc(Long ecId, String codeEC, String libelle);
}
