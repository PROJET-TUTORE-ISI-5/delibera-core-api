package com.delibera.portail.service;

import java.time.Instant;

/**
 * Code d'activation émis pour un étudiant (décision 0048). Le code en clair n'est donné qu'une
 * fois : seule son empreinte est conservée.
 */
public record CodeAccesEmis(Long etudiantId, String matricule, String nom, String prenom,
    String codeEcole, String code, Instant expireLe) {}
