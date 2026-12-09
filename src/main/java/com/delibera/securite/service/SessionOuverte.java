package com.delibera.securite.service;

import com.delibera.securite.domaine.CanalSession;
import java.time.Instant;

/**
 * Session ouverte d'un compte, pour « Mon compte ». Instants en UTC.
 *
 * @param appareil en-tête {@code User-Agent} de la connexion ; nul s'il était absent
 * @param canal client qui a ouvert la session (décision 0008)
 * @param courante vrai pour la session du jeton d'accès de la requête
 */
public record SessionOuverte(Long id, String appareil, String adresseIp, Instant ouverteLe,
    Instant derniereActivite, CanalSession canal, boolean courante) {}
