package com.delibera.ecole.service;

/**
 * Ce que les autres modules lisent d'une école : identité affichée, fuseau et réglages d'accès.
 *
 * @param fuseauHoraire identifiant IANA, pour afficher les dates aux utilisateurs de l'école
 */
public record InfosEcole(Long id, String nom, String sigle, String fuseauHoraire,
    boolean active, boolean doubleAuthentification) {}
