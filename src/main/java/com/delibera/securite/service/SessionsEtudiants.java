package com.delibera.securite.service;

/**
 * Jetons des étudiants (décision 0048), pour le filtre de session de M1 ; mis en œuvre par le
 * portail (M10), qui en émet les jetons.
 *
 * <p>Un jeton étudiant porte {@link #CLAIM_TYPE} = {@link #TYPE}, un sujet
 * {@code etudiant:<compte>} (jamais un identifiant d'utilisateur) et la session {@code sid}. Il ne
 * sert que sur {@link #ROUTES} ; les jetons du personnel y sont refusés.
 */
public interface SessionsEtudiants {

  String CLAIM_TYPE = "typ";
  String TYPE = "ETUDIANT";
  String PREFIXE_SUJET = "etudiant:";
  /** Routes du portail étudiant. */
  String ROUTES = "/api/v1/etudiant/";
  /** Seule autorité d'une requête étudiante. */
  String AUTORITE = "ETUDIANT";

  /**
   * Vérifie que la session est ouverte, que le compte lui appartient et que l'école est active ;
   * note l'activité.
   *
   * @throws EchecAuthentificationException {@code SESSION_EXPIREE} ou {@code SESSION_REVOQUEE}
   */
  void verifier(long sessionId, long compteId);
}
