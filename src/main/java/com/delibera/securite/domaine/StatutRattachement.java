package com.delibera.securite.domaine;

/** État du rattachement d'un compte à une école (décision 0044). */
public enum StatutRattachement {
  /** Invitation envoyée, pas encore acceptée : l'école n'est pas encore accessible. */
  INVITE,
  /** Rattachement accepté (ou compte créé par l'école) : l'école est accessible s'il est actif. */
  ACTIF
}
