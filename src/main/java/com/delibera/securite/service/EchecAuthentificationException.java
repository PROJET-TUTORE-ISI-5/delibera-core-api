package com.delibera.securite.service;

import com.delibera.commun.erreur.ExceptionMetier;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;

/**
 * Refus pendant la connexion ou le renouvellement d'une session (CU00).
 *
 * <p>La transaction n'est pas annulée par ces refus : un échec compté, un verrouillage ou une
 * révocation sont enregistrés même si la réponse est une erreur.
 */
public class EchecAuthentificationException extends ExceptionMetier {

  private EchecAuthentificationException(HttpStatus statut, String titre, String code,
      String message) {
    super(statut, titre, code, message);
  }

  /** Réponse neutre : adresse inconnue, mot de passe faux, compte non activé ou verrouillé. */
  public static EchecAuthentificationException identifiantsInvalides() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED, "Connexion refusée",
        "IDENTIFIANTS_INVALIDES", "Adresse e-mail ou mot de passe incorrect.");
  }

  /** Mot de passe vérifié, mais compte désactivé. */
  public static EchecAuthentificationException compteDesactive() {
    return new EchecAuthentificationException(HttpStatus.FORBIDDEN, "Connexion refusée",
        "COMPTE_DESACTIVE",
        "Votre compte est désactivé. Contactez l'administrateur de votre école.");
  }

  /** Mot de passe vérifié, mais école suspendue (sans le motif de la suspension). */
  public static EchecAuthentificationException ecoleSuspendue() {
    return new EchecAuthentificationException(HttpStatus.FORBIDDEN, "Connexion refusée",
        "ECOLE_SUSPENDUE", "L'accès de votre école à Délibéra est suspendu.");
  }

  /** Jeton d'étape absent, inconnu, expiré, consommé, révoqué ou d'une autre étape. */
  public static EchecAuthentificationException jetonEtapeInvalide() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED, "Étape expirée",
        "JETON_ETAPE_INVALIDE", "Cette étape a expiré. Reconnectez-vous.");
  }

  /** Lien d'activation inconnu, expiré, déjà utilisé, remplacé, ou compte déjà activé. */
  public static EchecAuthentificationException lienInvalide() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED, "Lien expiré",
        "LIEN_INVALIDE", "Ce lien n'est plus valable. Demandez-en un nouveau depuis « Mot de passe "
        + "oublié ? » ou auprès de l'administrateur de votre école.");
  }

  /** Nouveau code par e-mail demandé trop tôt, avec les secondes restantes (décision 0038). */
  public static EchecAuthentificationException renvoiTropTot(long secondesRestantes) {
    EchecAuthentificationException exception = new EchecAuthentificationException(
        HttpStatus.TOO_MANY_REQUESTS, "Renvoi trop tôt", "RENVOI_TROP_TOT",
        "Un code vient d'être envoyé. Patientez avant d'en demander un nouveau.");
    exception.ajouterPropriete("secondesRestantes", secondesRestantes);
    return exception;
  }

  /** Code TOTP ou code e-mail faux, avec le nombre d'essais restants avant le verrouillage. */
  public static EchecAuthentificationException codeInvalide(int tentativesRestantes) {
    EchecAuthentificationException exception = new EchecAuthentificationException(
        HttpStatus.UNPROCESSABLE_CONTENT, "Code incorrect", "CODE_INVALIDE",
        "Le code saisi est incorrect.");
    exception.ajouterPropriete("tentativesRestantes", tentativesRestantes);
    return exception;
  }

  /** Compte verrouillé par le code TOTP faux de trop (423, après vérification du mot de passe). */
  public static EchecAuthentificationException compteVerrouille(LocalDateTime jusqua) {
    EchecAuthentificationException exception = new EchecAuthentificationException(
        HttpStatus.LOCKED, "Compte verrouillé", "COMPTE_VERROUILLE",
        "Trop d'échecs : votre compte est verrouillé pendant quelques minutes.");
    exception.ajouterPropriete("verrouilleJusqua", jusqua.toString());
    return exception;
  }

  /** Enrôlement à confirmer sans avoir été démarré. */
  public static EchecAuthentificationException enrolementNonDemarre() {
    return new EchecAuthentificationException(HttpStatus.CONFLICT, "Enrôlement non démarré",
        "ENROLEMENT_NON_DEMARRE", "Affichez d'abord le QR code de l'application.");
  }

  /** Inactivité de plus de 30 min ou session de plus de 12 h. */
  public static EchecAuthentificationException sessionExpiree() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED, "Session expirée",
        "SESSION_EXPIREE", "Votre session a expiré. Reconnectez-vous.");
  }

  /** Déconnexion, désactivation, retrait de rôle ou réemploi du jeton de renouvellement. */
  public static EchecAuthentificationException sessionRevoquee() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED, "Session fermée",
        "SESSION_REVOQUEE", "Votre session a été fermée. Reconnectez-vous.");
  }

  /** Deux onglets renouvellent en même temps : le client réessaie. */
  public static EchecAuthentificationException renouvellementConcurrent() {
    return new EchecAuthentificationException(HttpStatus.UNAUTHORIZED,
        "Renouvellement concurrent", "RENOUVELLEMENT_CONCURRENT",
        "La session vient d'être renouvelée. Réessayez.");
  }

  /** Décision 0054 : un compte de la plateforme se connecte sur le web depuis la console seule. */
  public static EchecAuthentificationException consoleRequise() {
    return new EchecAuthentificationException(HttpStatus.FORBIDDEN, "Connexion refusée",
        "CONSOLE_REQUISE",
        "Les comptes de la plateforme se connectent depuis l'adresse de la console.");
  }

  /** Décision 0054 : la console n'ouvre de session que pour les comptes de la plateforme. */
  public static EchecAuthentificationException consoleReservee() {
    return new EchecAuthentificationException(HttpStatus.FORBIDDEN, "Connexion refusée",
        "CONSOLE_RESERVEE", "Cette adresse est réservée aux comptes de la plateforme.");
  }

  /** En-tête {@code Origin} absent ou hors de la liste des origines autorisées. */
  public static EchecAuthentificationException origineNonAutorisee() {
    return new EchecAuthentificationException(HttpStatus.FORBIDDEN, "Origine refusée",
        "ORIGINE_NON_AUTORISEE", "Cette requête ne vient pas d'une origine autorisée.");
  }
}
