package com.delibera.securite.service;

/**
 * Connexion et sessions (CU00, cahier de conception §6.1.8, décisions 0001 et 0004).
 *
 * <p>Routes publiques : ces méthodes ne portent pas de {@code @PreAuthorize}. Le compte visé est
 * toujours retrouvé à partir d'un jeton remis par le serveur, jamais d'un identifiant envoyé par
 * le client.
 */
public interface AuthService {

  /**
   * Vérifie l'e-mail et le mot de passe, puis ouvre la session ou renvoie l'étape suivante.
   *
   * @throws EchecAuthentificationException {@code IDENTIFIANTS_INVALIDES} (neutre),
   *     {@code COMPTE_DESACTIVE} ou {@code ECOLE_SUSPENDUE}
   */
  ResultatConnexion connecter(String email, String motDePasse, String adresseIp);

  /** Étape {@code CODE_TOTP}. */
  ResultatConnexion verifierCode(String jetonEtape, String codeTotp);

  /** Étape {@code CHANGEMENT_MOT_DE_PASSE}. */
  ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse);

  /** Étape {@code ENROLEMENT_TOTP} : génère le secret de la nouvelle application. */
  EnrolementTotp demarrerEnrolement(String jetonEtape);

  /** Étape {@code ENROLEMENT_TOTP} : confirme l'application par un de ses codes. */
  ResultatConnexion confirmerEnrolement(String jetonEtape, String codeTotp);

  /**
   * Émet un nouveau jeton d'accès et un nouveau jeton de renouvellement (rotation).
   *
   * @throws EchecAuthentificationException {@code SESSION_EXPIREE}, {@code SESSION_REVOQUEE} ou
   *     {@code RENOUVELLEMENT_CONCURRENT}
   */
  JetonsSession renouveler(String jetonRenouvellement);

  /** Ferme la session donnée (déconnexion avec le jeton d'accès). */
  void deconnecter(Long sessionId);

  /** Ferme la session du jeton de renouvellement (déconnexion avec le cookie). Sans effet s'il
   * est inconnu. */
  void deconnecterParJeton(String jetonRenouvellement);
}
