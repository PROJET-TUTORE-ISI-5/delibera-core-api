package com.delibera.securite.service;

import org.springframework.security.access.prepost.PreAuthorize;

/**
 * « Mon compte » de l'utilisateur connecté ([Proposition] du SPEC, section 7). Le compte est
 * toujours celui du jeton d'accès, jamais un identifiant envoyé par le client.
 */
public interface MonCompteService {

  /**
   * Profil, rôles valables, permissions et état de la double authentification. Aucune
   * permission exigée : tout compte connecté lit le sien.
   *
   * @throws EchecAuthentificationException {@code SESSION_REVOQUEE} si le compte n'existe plus
   */
  @PreAuthorize("isAuthenticated()")
  CompteCourant lire(Long utilisateurId);
}
