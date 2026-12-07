package com.delibera.ecole.service;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * École de l'utilisateur connecté (« Paramétrer son école », [Proposition] du SPEC validée le
 * 08/12/2026). L'école est toujours celle du jeton ; un compte sans école (plateforme) reçoit
 * 403. Le code et le statut restent réservés à la plateforme (CU15).
 */
public interface EcoleCouranteService {

  /**
   * Identité et réglages de l'école, pour l'en-tête du client. Avec {@code PARAM_GERER}, aussi le
   * nombre de comptes actifs.
   */
  @PreAuthorize("isAuthenticated()")
  EcoleCourante lire();

  /**
   * Modifie le nom, le sigle, le fuseau ou la double authentification ; un champ nul ne change
   * pas. Activer la double authentification ne ferme pas les sessions : le code est demandé à la
   * connexion suivante. Chaque changement est journalisé ({@code ECOLE_MODIFIEE}).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code NOM_OBLIGATOIRE},
   *     {@code SIGLE_INVALIDE}, {@code FUSEAU_HORAIRE_INVALIDE}
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  EcoleCourante parametrer(String nom, String sigle, String fuseauHoraire,
      Boolean doubleAuthentification);

  /**
   * École du jeton.
   *
   * @param logo toujours faux tant que le dépôt du logo (M8) n'existe pas
   * @param nombreComptesActifs comptes non désactivés ; nul sans {@code PARAM_GERER}
   */
  record EcoleCourante(String code, String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification, boolean logo, Long nombreComptesActifs) {}
}
