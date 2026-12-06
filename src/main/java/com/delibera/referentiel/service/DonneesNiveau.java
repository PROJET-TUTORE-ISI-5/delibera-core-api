package com.delibera.referentiel.service;

/**
 * Informations d'un niveau à créer ou à remplacer.
 *
 * @param niveauSuivantId niveau suivant dans le parcours, éventuellement d'un autre cycle ;
 *     {@code null} pour une sortie de parcours
 */
public record DonneesNiveau(String code, int numero, String libelle, boolean diplomant,
    Long cycleId, Long niveauSuivantId) {}
