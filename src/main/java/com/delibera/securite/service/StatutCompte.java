package com.delibera.securite.service;

/** État d'un compte, pour la liste et la fiche des utilisateurs (CU12). */
public enum StatutCompte {
  /** Lien d'activation envoyé, mot de passe pas encore choisi. */
  EN_ATTENTE_ACTIVATION,
  /** Compte utilisable. */
  ACTIF,
  /** Trop d'échecs : connexion impossible jusqu'à {@code verrouilleJusqua}. */
  VERROUILLE,
  /** Désactivé par l'administrateur. */
  DESACTIVE,
  /** Compte d'une autre école invité, pas encore accepté (décision 0044). */
  INVITATION_ENVOYEE
}
