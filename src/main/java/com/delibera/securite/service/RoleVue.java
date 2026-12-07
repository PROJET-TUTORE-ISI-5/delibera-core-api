package com.delibera.securite.service;

import java.util.List;

/**
 * Rôle tel que l'administrateur d'école le voit (CU16).
 *
 * @param predefini vrai pour un rôle prédéfini : lecture seule, mais duplicable
 * @param permissions codes des permissions accordées, triés
 */
public record RoleVue(Long id, String code, String libelle, boolean predefini,
    List<String> permissions) {}
