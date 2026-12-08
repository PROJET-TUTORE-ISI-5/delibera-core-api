package com.delibera.referentiel.service;

import com.delibera.referentiel.service.VuesReferentiel.DonneesMaquette;
import com.delibera.referentiel.service.VuesReferentiel.MaquetteVue;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Maquette de chaque année : UE programmées, enseignements et types d'évaluation (CU01, BF03).
 * Lecture : authentifié ; écriture : {@code REFERENTIEL_GERER}. Une année clôturée ou archivée ne
 * change plus. Chaque changement est journalisé.
 */
public interface MaquetteService {

  /** UE programmées, filtrées par année et par niveau s'ils sont donnés. */
  @PreAuthorize("isAuthenticated()")
  List<MaquetteVue> lister(Long anneeId, Long niveauId);

  @PreAuthorize("isAuthenticated()")
  MaquetteVue lire(Long maquetteId);

  /**
   * @throws com.delibera.commun.erreur.ConflitException {@code MAQUETTE_DEJA_DEFINIE} si l'UE est
   *     déjà programmée à ce niveau et à ce semestre
   * @throws com.delibera.commun.erreur.RegleMetierException règles de {@code MaquetteUE} et
   *     d'{@code Enseignement}, par exemple {@code POURCENTAGES_INVALIDES}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  MaquetteVue creer(DonneesMaquette donnees);

  /** Remplace toute l'UE programmée ; un enseignement du même EC garde son identifiant. */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  MaquetteVue modifier(Long maquetteId, DonneesMaquette donnees);

  /**
   * Retire l'UE de la maquette de son année.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_MODIFIABLE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  void supprimer(Long maquetteId);
}
