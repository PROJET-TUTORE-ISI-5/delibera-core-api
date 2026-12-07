package com.delibera.securite.service;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Rôles et permissions d'une école (CU16, [Proposition] du SPEC section 7, validée). L'école est
 * toujours celle de l'utilisateur connecté.
 *
 * <p>Les rôles prédéfinis sont en lecture seule mais duplicables. Le rôle de l'administrateur de
 * la plateforme ({@code ECOLE_GERER}) n'est jamais montré à une école. Les comptes qui portent un
 * rôle modifié en bénéficient dès leur requête suivante (permissions relues à chaque requête).
 */
public interface RoleService {

  /**
   * Rôles prédéfinis puis rôles de l'école, avec leurs permissions. Ouvert aussi à
   * {@code UTILISATEUR_GERER}, pour choisir le rôle d'une affectation (CU12).
   */
  @PreAuthorize("hasAnyAuthority('ROLE_GERER', 'UTILISATEUR_GERER')")
  List<RoleVue> lister();

  /** Les 17 permissions proposées aux écoles ({@code ECOLE_GERER} exclue). */
  @PreAuthorize("hasAuthority('ROLE_GERER')")
  List<PermissionVue> listerPermissions();

  /**
   * Crée un rôle personnalisé dans l'école.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_ROLE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code PERMISSION_INCONNUE},
   *     {@code PERMISSION_RESERVEE_PLATEFORME}, {@code CODE_OBLIGATOIRE},
   *     {@code LIBELLE_OBLIGATOIRE}
   */
  @PreAuthorize("hasAuthority('ROLE_GERER')")
  RoleVue creer(String code, String libelle, List<String> permissions);

  /**
   * Remplace le libellé et les permissions d'un rôle de l'école. Le code ne change pas.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException rôle inconnu dans l'école
   * @throws com.delibera.commun.erreur.RegleMetierException
   *     {@code ROLE_PREDEFINI_NON_MODIFIABLE}, {@code PERMISSION_INCONNUE},
   *     {@code PERMISSION_RESERVEE_PLATEFORME}
   */
  @PreAuthorize("hasAuthority('ROLE_GERER')")
  RoleVue modifier(Long roleId, String libelle, List<String> permissions);

  /**
   * Supprime un rôle de l'école qui n'est plus attribué.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code ROLE_ATTRIBUE}
   * @throws com.delibera.commun.erreur.RegleMetierException
   *     {@code ROLE_PREDEFINI_NON_MODIFIABLE}
   */
  @PreAuthorize("hasAuthority('ROLE_GERER')")
  void supprimer(Long roleId);

  /**
   * Crée dans l'école une copie d'un rôle visible (prédéfini ou de l'école), avec ses permissions.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_ROLE_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('ROLE_GERER')")
  RoleVue dupliquer(Long roleId, String code, String libelle);
}
