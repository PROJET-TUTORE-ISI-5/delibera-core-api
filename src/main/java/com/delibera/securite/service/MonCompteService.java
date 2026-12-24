package com.delibera.securite.service;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * « Mon compte » de l'utilisateur connecté ([Proposition] du SPEC, sections 4 et 7). Le compte et
 * la session sont toujours ceux du jeton d'accès ({@code sub}, {@code sid}), jamais des
 * identifiants envoyés par le client. Aucune permission exigée : tout compte connecté gère le
 * sien.
 */
public interface MonCompteService {

  /**
   * Profil, rôles valables, permissions et état de la double authentification.
   *
   * @throws EchecAuthentificationException {@code SESSION_REVOQUEE} si le compte n'existe plus
   */
  @PreAuthorize("isAuthenticated()")
  CompteCourant lire(Long utilisateurId);

  /**
   * Change le mot de passe (politique de la SPEC, section 6). Les autres sessions du compte sont
   * révoquées ; la session courante reste ouverte.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code MOT_DE_PASSE_ACTUEL_INCORRECT}
   *     (422) : l'échec compte dans les 5 échecs du verrouillage
   * @throws EchecAuthentificationException {@code COMPTE_VERROUILLE} (423) pendant un
   *     verrouillage : le mot de passe actuel n'est alors pas vérifié
   * @throws MotDePasseNonConformeException si le nouveau mot de passe ne respecte pas la politique
   */
  @PreAuthorize("isAuthenticated()")
  void changerMotDePasse(Long utilisateurId, Long sessionCourante, String motDePasseActuel,
      String nouveauMotDePasse);

  /**
   * Changement d'application d'authentification, première étape : un code de l'application
   * actuelle, puis un nouveau secret. L'ancien secret reste seul valable jusqu'à la confirmation.
   *
   * @throws com.delibera.commun.erreur.ConflitException
   *     {@code AUCUNE_APPLICATION_AUTHENTIFICATION} (409) si le compte n'en a pas
   * @throws EchecAuthentificationException {@code CODE_INVALIDE} (422, échec compté) ou
   *     {@code COMPTE_VERROUILLE} (423)
   */
  @PreAuthorize("isAuthenticated()")
  EnrolementTotp demarrerChangementApplication(Long utilisateurId, String codeActuel);

  /**
   * Activation d'une application d'authentification par un compte qui n'en a pas (décision
   * 0038), première étape : un nouveau secret, à confirmer par
   * {@link #confirmerChangementApplication}. Une fois confirmée, le code de l'application
   * remplace le code par e-mail à la connexion. La session prouve déjà le second facteur (code
   * e-mail) : aucun code n'est demandé ici.
   *
   * @throws com.delibera.commun.erreur.ConflitException
   *     {@code APPLICATION_DEJA_ENREGISTREE} (409) si le compte en a déjà une
   * @throws EchecAuthentificationException {@code COMPTE_VERROUILLE} (423)
   */
  @PreAuthorize("isAuthenticated()")
  EnrolementTotp demarrerActivationApplication(Long utilisateurId);

  /**
   * Changement ou activation d'application d'authentification, seconde étape : un code de la
   * nouvelle application la confirme (et remplace l'ancien secret s'il y en avait un).
   *
   * @throws EchecAuthentificationException {@code ENROLEMENT_NON_DEMARRE} (409),
   *     {@code CODE_INVALIDE} (422, échec compté) ou {@code COMPTE_VERROUILLE} (423)
   */
  @PreAuthorize("isAuthenticated()")
  void confirmerChangementApplication(Long utilisateurId, String code);

  /** Sessions ouvertes du compte, de la plus récemment active à la plus ancienne. */
  @PreAuthorize("isAuthenticated()")
  List<SessionOuverte> listerSessions(Long utilisateurId, Long sessionCourante);

  /**
   * Ferme une session du compte (la courante comprise).
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException si la session n'est pas une
   *     session ouverte de ce compte
   */
  @PreAuthorize("isAuthenticated()")
  void fermerSession(Long utilisateurId, Long sessionId);

  /**
   * Ferme toutes les sessions du compte sauf la courante.
   *
   * @return nombre de sessions fermées
   */
  @PreAuthorize("isAuthenticated()")
  int fermerAutresSessions(Long utilisateurId, Long sessionCourante);
}
