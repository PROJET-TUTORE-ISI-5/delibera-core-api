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
   * Compose le jury (CU17) : exactement un président, au moins un membre, comptes actifs de
   * l'école. Les personnes nouvellement désignées, ou dont la qualité change, sont prévenues par
   * courriel (M10).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code JURY_INVALIDE},
   *     {@code DELIBERATION_NON_MODIFIABLE}
   */
  @PreAuthorize("hasAuthority('JURY_CONSTITUER')")
  DeliberationVue constituerJury(Long deliberationId, Long presidentId, List<Long> membreIds);

  /**
   * Ouvre la séance (PRE_DELIBEREE → EN_SEANCE) : président du jury (DELIB_VALIDER) ou
   * gestionnaire (PREDELIB_LANCER), décision 0019.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_INTERDITE},
   *     {@code JURY_INVALIDE}, {@code DELIBERATION_NON_MODIFIABLE}
   */
  @PreAuthorize("isAuthenticated()")
  DeliberationVue ouvrirSeance(Long deliberationId);

  /**
   * Délibérations que l'utilisateur peut consulter : DOSSIER_CONSULTER sur leur niveau, par un
   * rôle ou comme membre de leur jury, ou JURY_CONSTITUER sur leur niveau (décision 0030).
   *
   * @throws com.delibera.commun.erreur.AccesRefuseException pour un compte de la plateforme
   *     (BNF13)
   */
  @PreAuthorize("isAuthenticated()")
  List<DeliberationVue> lister(Long anneeId, Long niveauId, StatutDeliberation statut);

  /**
   * Portée d'une délibération, sans contrôle d'accès : réservée aux modules qui vérifient
   * eux-mêmes la permission sur la cible (M8).
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException délibération inconnue
   */
  @PreAuthorize("isAuthenticated()")
  PorteeDeliberation portee(Long deliberationId);

  /**
   * Une délibération, avec ses versions figées : DOSSIER_CONSULTER, ou JURY_CONSTITUER pour
   * composer son jury (décision 0030).
   */
  @PreAuthorize("isAuthenticated()")
  DeliberationVue lire(Long deliberationId);

  /**
   * Comptes actifs de l'école, désignables dans le jury de cette délibération (JURY_CONSTITUER
   * sur son niveau, décision 0030) : sans UTILISATEUR_GERER.
   */
  @PreAuthorize("hasAuthority('JURY_CONSTITUER')")
  List<CompteDesignable> comptesDesignables(Long deliberationId);

  /** Situations en vigueur, filtrées par état proposé (DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  List<SituationVue> situations(Long deliberationId, EtatDecision etat);
}
