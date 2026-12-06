package com.delibera.referentiel.service;

/**
 * Niveau vu par les autres modules, avec son cycle, par exemple pour afficher « Ing 3 · Cycle
 * Ingénieur » comme périmètre d'une affectation de rôle (M1).
 */
public record NiveauResume(Long id, String code, String libelle, Long cycleId,
    String libelleCycle) {}
