package com.delibera.securite.service;

import java.time.Duration;

/**
 * Jetons d'une session ouverte ou renouvelée.
 *
 * @param jetonAcces jeton JWT, renvoyé dans le corps de la réponse
 * @param expireDans validité du jeton d'accès, en secondes
 * @param jetonRenouvellement jeton opaque, posé uniquement dans le cookie
 *     {@code delibera_renouvellement} (décision 0004), jamais dans un corps de réponse
 * @param dureeCookie temps restant avant la fin de la session (12 h depuis son ouverture)
 */
public record JetonsSession(String jetonAcces, long expireDans, String jetonRenouvellement,
    Duration dureeCookie) {

  @Override
  public String toString() {
    return "JetonsSession[expireDans=" + expireDans + "]";
  }
}
