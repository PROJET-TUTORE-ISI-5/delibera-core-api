package com.delibera.portail.service;

import com.delibera.commun.erreur.ExceptionMetier;
import org.springframework.http.HttpStatus;

/**
 * Refus à la connexion d'un étudiant (décision 0048). La transaction n'est pas annulée : l'échec
 * compté et le verrouillage restent enregistrés.
 */
public class EchecConnexionEtudiant extends ExceptionMetier {

  private EchecConnexionEtudiant(HttpStatus statut, String code, String message) {
    super(statut, "Connexion refusée", code, message);
  }

  /** Réponse neutre : école, matricule ou secret faux, code expiré, compte verrouillé. */
  static EchecConnexionEtudiant identifiantsInvalides() {
    return new EchecConnexionEtudiant(HttpStatus.UNAUTHORIZED, "IDENTIFIANTS_INVALIDES",
        "Code de l'école, matricule ou mot de passe incorrect.");
  }

  static EchecConnexionEtudiant codeInvalide() {
    return new EchecConnexionEtudiant(HttpStatus.UNAUTHORIZED, "CODE_ACCES_INVALIDE",
        "Code de l'école, matricule ou code d'activation incorrect, ou code expiré. "
            + "Demandez un nouveau code à votre école.");
  }

  /** Secret juste, mais école suspendue. */
  static EchecConnexionEtudiant ecoleSuspendue() {
    return new EchecConnexionEtudiant(HttpStatus.FORBIDDEN, "ECOLE_SUSPENDUE",
        "L'accès à votre école est suspendu.");
  }
}
