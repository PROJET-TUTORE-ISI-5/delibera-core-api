package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Délibérations (M7) : création, pré-délibération (CU04, A1) et consultation. Les droits de
 * consultation viennent d'un rôle ou, avec le lot 2, de la qualité de membre du jury : ces
 * méthodes vérifient la permission dans le service (décision 0019).
 */
public interface DeliberationService {

  /**
   * Crée la délibération d'une année ouverte et d'un niveau (statut EN_PREPARATION).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_OUVERTE}
   * @throws com.delibera.commun.erreur.ConflitException {@code DELIBERATION_EXISTANTE}
   */
  @PreAuthorize("hasAuthority('PREDELIB_LANCER')")
  DeliberationVue creer(Long anneeId, Long niveauId);

  /**
   * Lance (ou relance) la pré-délibération : fige les paramètres et les règles au premier
   * lancement, calcule chaque situation (M6), l'enregistre comme nouvelle version en vigueur.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code AUCUN_PARAMETRE_ACTIF},
   *     {@code DELIBERATION_NON_MODIFIABLE}, {@code TRANSITION_INTERDITE}
   */
  @PreAuthorize("hasAuthority('PREDELIB_LANCER')")
  RapportPreDeliberation lancerPreDeliberation(Long deliberationId);

  /**
   * Délibérations que l'utilisateur peut consulter (DOSSIER_CONSULTER sur leur niveau). Le lot 2
   * ouvrira la liste aux membres de jury sans cette permission par un rôle.
   */
  @PreAuthorize("hasAuthority('DOSSIER_CONSULTER')")
  List<DeliberationVue> lister(Long anneeId, Long niveauId, StatutDeliberation statut);

  /** Une délibération, avec ses versions figées (DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  DeliberationVue lire(Long deliberationId);

  /** Situations en vigueur, filtrées par état proposé (DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  List<SituationVue> situations(Long deliberationId, EtatDecision etat);
}
