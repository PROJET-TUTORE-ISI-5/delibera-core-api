package com.delibera.portail.service;

/**
 * Jetons d'une session étudiante (décision 0048) : jeton d'accès JWT et jeton de renouvellement
 * opaque, à usage unique, rendu dans le corps de la réponse.
 *
 * @param expireDans validité du jeton d'accès, en secondes
 */
public record JetonsEtudiant(String jetonAcces, long expireDans, String jetonRenouvellement) {}
