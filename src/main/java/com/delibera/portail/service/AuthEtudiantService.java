package com.delibera.portail.service;

/**
 * Connexion des étudiants au portail (décision 0048) : routes publiques, sans
 * {@code @PreAuthorize}. L'étudiant se désigne par le code de son école et son matricule.
 */
public interface AuthEtudiantService {

  /**
   * Emploie le code d'activation : l'étudiant choisit son mot de passe et sa session s'ouvre. Ses
   * autres sessions sont fermées.
   *
   * @throws EchecConnexionEtudiant {@code CODE_ACCES_INVALIDE}
   * @throws com.delibera.securite.service.MotDePasseNonConformeException le code reste valable
   */
  JetonsEtudiant activer(String codeEcole, String matricule, String code, String motDePasse);

  /** @throws EchecConnexionEtudiant {@code IDENTIFIANTS_INVALIDES} ou {@code ECOLE_SUSPENDUE} */
  JetonsEtudiant connecter(String codeEcole, String matricule, String motDePasse);

  /**
   * Nouveau jeton d'accès ; le jeton de renouvellement est remplacé.
   *
   * @throws com.delibera.securite.service.EchecAuthentificationException
   *     {@code SESSION_EXPIREE} ou {@code SESSION_REVOQUEE}
   */
  JetonsEtudiant renouveler(String jetonRenouvellement);

  /** Ferme la session ; sans effet si le jeton est inconnu. */
  void deconnecter(String jetonRenouvellement);
}
