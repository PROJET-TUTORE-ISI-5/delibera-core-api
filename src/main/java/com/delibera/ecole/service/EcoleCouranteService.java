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
   * Dépose ou remplace le logo (décision 0034) ; journalisé ({@code ECOLE_MODIFIEE}).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code LOGO_FORMAT_INVALIDE},
   *     {@code LOGO_TROP_VOLUMINEUX}, {@code LOGO_NON_CARRE} : le logo actuel reste en place
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  EcoleCourante changerLogo(byte[] contenu, String nomFichier);

  /** Retire le logo : l'en-tête revient au sigle. Sans effet sans logo. */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  EcoleCourante retirerLogo();

  /**
   * Logo de l'école du jeton.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException si aucun logo n'est déposé
   */
  @PreAuthorize("isAuthenticated()")
  Logo logo();

  /**
   * École du jeton.
   *
   * @param logo un logo est déposé
   * @param nombreComptesActifs comptes non désactivés ; nul sans {@code PARAM_GERER}
   */
  record EcoleCourante(String code, String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification, boolean logo, Long nombreComptesActifs) {}
}
