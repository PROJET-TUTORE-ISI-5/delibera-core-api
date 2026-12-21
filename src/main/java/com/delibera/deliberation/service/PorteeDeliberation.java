package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.StatutDeliberation;

/**
 * Portée d'une délibération, pour les modules qui contrôlent eux-mêmes l'accès (M8) : niveau et
 * cycle de la cible (A8), statut et président du jury.
 *
 * @param presidentId utilisateur président du jury ; nul avant la constitution du jury
 */
public record PorteeDeliberation(Long id, Long cycleId, Long niveauId, String annee,
    String niveau, StatutDeliberation statut, Long presidentId) {}
