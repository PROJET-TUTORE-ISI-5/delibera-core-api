package com.delibera.ecole.service;

/**
 * Ce qu'une page publique montre d'une école avant la connexion, sur son adresse
 * {@code <code>.delibera.space} (décision 0053) : identité affichée seulement.
 *
 * @param logo vrai si un logo est déposé
 */
public record VitrineEcole(String code, String nom, String sigle, boolean logo) {}
