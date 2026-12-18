package com.delibera.importation.domaine;

/** Raison de l'inscription à un enseignement (SPEC M5, section 6). */
public enum MotifInscriptionEC {
  /** Enseignement du niveau de l'étudiant, ouvert à sa filière et à sa spécialité. */
  NORMAL,
  /** EC à repasser, d'un niveau antérieur (dette, M6). */
  DETTE
}
