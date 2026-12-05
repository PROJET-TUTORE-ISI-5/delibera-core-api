package com.delibera.securite.service;

/**
 * Identité affichée pendant les étapes de la connexion, une fois le mot de passe vérifié.
 *
 * @param nomEcole nul pour l'administrateur de la plateforme
 * @param sigleEcole nul pour l'administrateur de la plateforme
 */
public record IdentiteConnexion(String prenom, String nom, String email, String nomEcole,
    String sigleEcole) {}
