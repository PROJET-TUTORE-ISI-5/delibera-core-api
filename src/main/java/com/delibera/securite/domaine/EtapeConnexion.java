package com.delibera.securite.domaine;

/**
 * Étape qui reste à franchir avant l'ouverture d'une session (décision 0001), dans l'ordre où le
 * système les demande.
 */
public enum EtapeConnexion {
  /** L'école exige la double authentification et le compte a un secret TOTP. */
  CODE_TOTP,
  /** Le compte doit changer son mot de passe. */
  CHANGEMENT_MOT_DE_PASSE,
  /** L'école exige la double authentification et le compte n'a pas encore de secret. */
  ENROLEMENT_TOTP
}
