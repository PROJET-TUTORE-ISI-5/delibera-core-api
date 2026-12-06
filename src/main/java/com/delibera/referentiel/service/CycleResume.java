package com.delibera.referentiel.service;

/** Cycle vu par les autres modules, par exemple comme périmètre d'une affectation de rôle (M1). */
public record CycleResume(Long id, String code, String libelle) {}
