package com.delibera.securite.service;

import com.delibera.securite.domaine.CanalSession;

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
  ResultatConnexion connecter(String email, String motDePasse, String adresseIp,
      CanalSession canal);

  /** Connexion depuis le site web : session WEB. */
  ResultatConnexion connecter(String email, String motDePasse, String adresseIp);

  /**
   * Active un compte avec son lien (CU12, décision 0003) : le mot de passe choisi est vérifié par
   * la politique, puis la session s'ouvre ou l'étape suivante est demandée (en général
   * {@code ENROLEMENT_TOTP}).
   *
   * @throws EchecAuthentificationException {@code LIEN_INVALIDE}, {@code COMPTE_DESACTIVE} ou
   *     {@code ECOLE_SUSPENDUE}
   * @throws MotDePasseNonConformeException si le mot de passe ne respecte pas la politique ; le
   *     lien reste alors valable
   */
  ResultatConnexion activer(String jetonActivation, String motDePasse);

  /**
   * Mot de passe oublié (CU18) : met en file un lien de réinitialisation (30 min, usage unique)
   * qui annule les précédents. Compte non activé : un nouveau lien d'activation part à la place.
   * Adresse inconnue, compte désactivé ou école suspendue : rien ne part. Ne lève jamais
   * d'exception métier, pour ne pas révéler les comptes.
   */
  void demanderReinitialisation(String email);

  /**
   * Choisit un nouveau mot de passe avec le lien de réinitialisation (CU18) : le jeton est
   * consommé, les autres liens, les jetons d'étape et les sessions ouvertes sont révoqués. Un
   * verrouillage en cours n'est pas levé.
   *
   * @throws EchecAuthentificationException {@code LIEN_INVALIDE}, {@code COMPTE_DESACTIVE} ou
   *     {@code ECOLE_SUSPENDUE}
   * @throws MotDePasseNonConformeException si le mot de passe ne respecte pas la politique ; le
   *     lien reste alors valable
   */
  void reinitialiser(String jetonReinitialisation, String nouveauMotDePasse);

  /**
   * Adresse du compte d'un lien de réinitialisation encore valable, pour l'écran « Nouveau mot de
   * passe » (décision 0037). Lecture seule : le lien n'est ni consommé ni journalisé.
   *
   * @throws EchecAuthentificationException {@code LIEN_INVALIDE} (lien expiré, déjà utilisé,
   *     remplacé, inconnu, ou compte non activé), {@code COMPTE_DESACTIVE} ou
   *     {@code ECOLE_SUSPENDUE}
   */
  String adresseDuLienDeReinitialisation(String jetonReinitialisation);

  /**
   * Étapes {@code CODE_TOTP} (code de l'application) et {@code CODE_EMAIL} (code reçu par
   * e-mail, décision 0038) : le jeton d'étape dit lequel est attendu.
   */
  ResultatConnexion verifierCode(String jetonEtape, String codeTotp, CanalSession canal);

  /**
   * Étape {@code CODE_EMAIL} : envoie un nouveau code et renvoie un nouveau jeton d'étape ;
   * l'ancien code ne vaut plus rien (décision 0038).
   *
   * @throws EchecAuthentificationException {@code RENVOI_TROP_TOT} (429, avec
   *     {@code secondesRestantes}) moins de 45 s après l'envoi précédent ;
   *     {@code JETON_ETAPE_INVALIDE}
   */
  ResultatConnexion renvoyerCode(String jetonEtape);

  /** Étapes CODE_TOTP et CODE_EMAIL depuis le site web : session WEB. */
  ResultatConnexion verifierCode(String jetonEtape, String codeTotp);

  /** Étape {@code CHANGEMENT_MOT_DE_PASSE}. */
  ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse,
      CanalSession canal);

  /** Étape CHANGEMENT_MOT_DE_PASSE depuis le site web : session WEB. */
  ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse);

  /** Étape {@code ENROLEMENT_TOTP} : génère le secret de la nouvelle application. */
  EnrolementTotp demarrerEnrolement(String jetonEtape);

  /** Étape {@code ENROLEMENT_TOTP} : confirme l'application par un de ses codes. */
  ResultatConnexion confirmerEnrolement(String jetonEtape, String codeTotp, CanalSession canal);

  /** Étape ENROLEMENT_TOTP depuis le site web : session WEB. */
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
