package com.delibera.securite.service;

import com.delibera.securite.domaine.EtapeConnexion;

/**
 * Résultat d'une étape de la connexion (décision 0001) : soit la session ouverte, soit l'étape
 * suivante avec son jeton d'étape.
 *
 * @param session jetons de la session ; nul si une étape reste à franchir
 * @param etape étape attendue ; nulle si la session est ouverte
 * @param jetonEtape jeton opaque de l'étape attendue
 * @param jetonEtapeExpireDans validité du jeton d'étape, en secondes
 * @param identite identité de la personne, donnée après la vérification du mot de passe
 * @param tentativesRestantes essais restants avant le verrouillage, pour {@code CODE_TOTP}
 */
public record ResultatConnexion(JetonsSession session, EtapeConnexion etape, String jetonEtape,
    Long jetonEtapeExpireDans, IdentiteConnexion identite, Integer tentativesRestantes) {

  static ResultatConnexion ouverte(JetonsSession session, IdentiteConnexion identite) {
    return new ResultatConnexion(session, null, null, null, identite, null);
  }

  static ResultatConnexion etape(EtapeConnexion etape, String jetonEtape, long expireDans,
      IdentiteConnexion identite, Integer tentativesRestantes) {
    return new ResultatConnexion(null, etape, jetonEtape, expireDans, identite,
        tentativesRestantes);
  }

  /** Indique si la session est ouverte. */
  public boolean estOuverte() {
    return session != null;
  }

  @Override
  public String toString() {
    return "ResultatConnexion[ouverte=" + estOuverte() + ", etape=" + etape + "]";
  }
}
