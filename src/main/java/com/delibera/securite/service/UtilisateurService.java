package com.delibera.securite.service;

import com.delibera.securite.service.CompteVue.Affectation;
import com.delibera.securite.service.CompteVue.Fiche;
import com.delibera.securite.service.CompteVue.NouvelleAffectation;
import com.delibera.securite.service.CompteVue.Resume;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Comptes d'une école (CU12, [Proposition] du SPEC section 7, validée). L'école est toujours
 * celle de l'administrateur connecté : un compte d'une autre école est introuvable (404).
 *
 * <p>Désactiver un compte, retirer un rôle ou réinitialiser la double authentification révoque
 * aussitôt les sessions ouvertes du compte.
 */
public interface UtilisateurService {

  /**
   * Comptes de l'école, par nom puis prénom.
   *
   * @param recherche texte cherché dans le nom, le prénom et l'e-mail, sans tenir compte de la
   *     casse ; nul ou vide : tous les comptes
   * @param statut état du compte (décision 0036) ; nul : tous les états
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Page<Resume> lister(String recherche, StatutCompte statut, Pageable page);

  /** Fiche d'un compte de l'école. */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche fiche(Long utilisateurId);

  /**
   * Crée un compte dans l'école, avec ses premières affectations, et envoie le lien d'activation
   * (72 h).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE}, sur toute la
   *     plateforme et sans tenir compte de la casse
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche creer(String email, String prenom, String nom, List<NouvelleAffectation> affectations);

  /**
   * Corrige l'identité d'un compte ; un champ nul reste inchangé.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche modifier(Long utilisateurId, String email, String prenom, String nom);

  /** Désactive le compte et révoque ses sessions ; l'historique est conservé. */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche desactiver(Long utilisateurId);

  /** Réactive le compte. */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche reactiver(Long utilisateurId);

  /**
   * Lève un verrouillage avant la fin des 15 minutes.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code COMPTE_NON_VERROUILLE}
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche deverrouiller(Long utilisateurId);

  /**
   * Application d'authentification perdue : efface le secret TOTP et révoque les sessions. À la
   * connexion suivante, l'utilisateur enregistre une nouvelle application.
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Fiche reinitialiserDoubleAuthentification(Long utilisateurId);

  /**
   * Envoie un nouveau lien d'activation (72 h) ; les précédents ne sont plus valables.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code COMPTE_DEJA_ACTIVE}
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  void renvoyerLienActivation(Long utilisateurId);

  /**
   * Attribue un rôle sur un périmètre et une période. Le cycle ou le niveau doit appartenir à
   * l'école (M3).
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException compte ou rôle inconnu dans
   *     l'école
   * @throws com.delibera.commun.erreur.RegleMetierException {@code PERIMETRE_INTROUVABLE},
   *     {@code PERIMETRE_INVALIDE}, {@code DATE_DEBUT_OBLIGATOIRE}, {@code PERIODE_INVALIDE},
   *     {@code ROLE_INCOMPATIBLE}
   */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  Affectation affecterRole(Long utilisateurId, NouvelleAffectation affectation);

  /** Retire une affectation ; effet immédiat : les sessions du compte sont révoquées. */
  @PreAuthorize("hasAuthority('UTILISATEUR_GERER')")
  void retirerAffectation(Long utilisateurId, Long affectationId);
}
