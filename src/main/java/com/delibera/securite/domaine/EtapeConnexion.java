package com.delibera.securite.domaine;

/**
 * Étape qui reste à franchir avant l'ouverture d'une session (décision 0001), dans l'ordre où le
 * système les demande.
 */
public enum EtapeConnexion {
  /** Le compte a une application d'authentification (secret TOTP) : code de l'application. */
  CODE_TOTP,
  /**
   * Le compte n'a pas d'application d'authentification : code à 6 chiffres envoyé par e-mail
   * (décision 0038).
   */
  CODE_EMAIL,
  /** Le compte doit changer son mot de passe. */
  CHANGEMENT_MOT_DE_PASSE,
  /** L'école exige la double authentification et le compte n'a pas encore de secret. */
  ENROLEMENT_TOTP
}
