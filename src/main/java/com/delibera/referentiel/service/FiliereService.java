package com.delibera.referentiel.service;

import com.delibera.referentiel.service.VuesReferentiel.FiliereVue;
import com.delibera.referentiel.service.VuesReferentiel.SpecialiteVue;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Filières de l'école courante, les niveaux qu'elles couvrent et leurs spécialités (CU01, BF02).
 * Lecture : authentifié ; écriture : {@code REFERENTIEL_GERER}. Chaque changement est journalisé.
 */
public interface FiliereService {

  @PreAuthorize("isAuthenticated()")
  Page<FiliereVue> lister(Long cycleId, Pageable page);

  @PreAuthorize("isAuthenticated()")
  FiliereVue lire(Long filiereId);

  /**
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_FILIERE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code NIVEAUX_OBLIGATOIRES},
   *     {@code NIVEAU_HORS_CYCLE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  FiliereVue creer(String code, String libelle, Long cycleId, List<Long> niveauIds);

  /** Remplace le code et le libellé ; le cycle ne change pas. */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  FiliereVue modifier(Long filiereId, String code, String libelle);

  /**
   * Remplace les niveaux couverts.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code NIVEAU_UTILISE} si une classe ou
   *     une maquette relie encore la filière à un niveau retiré
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  FiliereVue definirNiveaux(Long filiereId, List<Long> niveauIds);

  @PreAuthorize("isAuthenticated()")
  Page<SpecialiteVue> listerSpecialites(Long filiereId, Pageable page);

  @PreAuthorize("isAuthenticated()")
  SpecialiteVue lireSpecialite(Long specialiteId);

  /** @throws com.delibera.commun.erreur.ConflitException {@code CODE_SPECIALITE_DEJA_UTILISE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  SpecialiteVue creerSpecialite(Long filiereId, String code, String libelle);

  /** Remplace le code et le libellé ; la filière ne change pas. */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  SpecialiteVue modifierSpecialite(Long specialiteId, String code, String libelle);
}
