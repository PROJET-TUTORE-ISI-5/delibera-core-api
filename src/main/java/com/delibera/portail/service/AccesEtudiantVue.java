package com.delibera.portail.service;

import java.time.Instant;

/**
 * Accès d'un étudiant au portail, pour l'écran du gestionnaire (décision 0048). Instants en UTC.
 *
 * @param codeExpireLe fin de validité du code en attente ; nulle sans code en attente
 */
public record AccesEtudiantVue(Long etudiantId, String matricule, String nom, String prenom,
    StatutAcces statut, Instant codeExpireLe, Instant derniereConnexion) {

  public enum StatutAcces {
    /** Aucun code émis. */
    SANS_ACCES,
    /** Code émis, pas encore employé ni expiré. */
    CODE_EN_ATTENTE,
    /** Code expiré sans avoir servi. */
    CODE_EXPIRE,
    /** L'étudiant a choisi son mot de passe. */
    ACTIF
  }
}
