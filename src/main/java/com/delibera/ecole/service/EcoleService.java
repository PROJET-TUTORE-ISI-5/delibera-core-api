package com.delibera.ecole.service;

import java.util.Optional;

/**
 * Lecture de l'état d'une école, pour les autres modules (M2).
 *
 * <p>Utilisé par M1 à chaque connexion et dans le contrôle d'accès A8 : une école suspendue ferme
 * l'accès à ses utilisateurs, et l'école décide si le code TOTP est exigé. Ces méthodes sont
 * internes à l'API : aucune route ne les expose, d'où l'absence de {@code @PreAuthorize}.
 */
public interface EcoleService {

  /**
   * Indique si les utilisateurs de l'école peuvent se connecter.
   *
   * @return {@code false} si l'école est suspendue ou n'existe pas
   */
  boolean estActive(Long ecoleId);

  /**
   * Indique si l'école exige le code TOTP à la connexion de ses utilisateurs.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException si l'école n'existe pas
   */
  boolean exigeDoubleAuthentification(Long ecoleId);

  /** Identité et réglages d'une école ; vide si l'identifiant est nul ou inconnu. */
  Optional<InfosEcole> infos(Long ecoleId);

  /**
   * Logo de l'école (décision 0034), pour l'en-tête des documents (M8) ; vide sans logo.
   * Un document déjà généré garde le logo de sa génération.
   */
  Optional<Logo> logo(Long ecoleId);

  /**
   * Logo en PNG carré de {@code cote} pixels pour les e-mails, que beaucoup de messageries
   * n'affichent pas en SVG ; un PNG déposé est rendu tel quel. Vide sans logo.
   */
  Optional<byte[]> logoPng(Long ecoleId, int cote);
}
