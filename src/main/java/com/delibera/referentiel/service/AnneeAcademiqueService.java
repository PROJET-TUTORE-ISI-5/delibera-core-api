package com.delibera.referentiel.service;

import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.service.VuesReferentiel.AnneeVue;
import com.delibera.referentiel.service.VuesReferentiel.SemestreVue;
import com.delibera.referentiel.service.VuesReferentiel.SessionVue;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Années académiques de l'école courante, leurs semestres et sessions (CU01, BF01). Lecture :
 * authentifié ; écriture : {@code REFERENTIEL_GERER}. Chaque changement est journalisé.
 */
public interface AnneeAcademiqueService {

  @PreAuthorize("isAuthenticated()")
  Page<AnneeVue> lister(Pageable page);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException année inconnue */
  @PreAuthorize("isAuthenticated()")
  AnneeVue lire(Long anneeId);

  /**
   * Crée une année en préparation.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_ANNEE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code DATES_INVALIDES}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  AnneeVue creer(String code, LocalDate dateDebut, LocalDate dateFin);

  /** @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_ANNEE_INVALIDE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  AnneeVue ouvrir(Long anneeId);

  /** @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_ANNEE_INVALIDE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  AnneeVue cloturer(Long anneeId);

  /** @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_ANNEE_INVALIDE} */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  AnneeVue archiver(Long anneeId);

  /** Semestres de l'année, par rang. */
  @PreAuthorize("isAuthenticated()")
  List<SemestreVue> semestres(Long anneeId);

  /**
   * @throws com.delibera.commun.erreur.ConflitException {@code RANG_SEMESTRE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_MODIFIABLE},
   *     {@code RANG_INVALIDE}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  SemestreVue ajouterSemestre(Long anneeId, String libelle, int rang);

  /** Sessions d'évaluation de l'année, par date. */
  @PreAuthorize("isAuthenticated()")
  List<SessionVue> sessions(Long anneeId);

  /**
   * @throws com.delibera.commun.erreur.ConflitException {@code SESSION_DEJA_DEFINIE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_MODIFIABLE},
   *     {@code DATES_INVALIDES}
   */
  @PreAuthorize("hasAuthority('REFERENTIEL_GERER')")
  SessionVue ajouterSession(Long anneeId, TypeSession type, LocalDate dateDebut,
      LocalDate dateFin);
}
