package com.delibera.portail.service;

import org.springframework.security.access.prepost.PreAuthorize;

/** Espace de l'étudiant connecté (décision 0048). */
public interface EspaceEtudiantService {

  /** Identité de l'étudiant et de son école. */
  record Moi(Long etudiantId, String matricule, String nom, String prenom, Ecole ecole) {

    public record Ecole(String nom, String sigle, String code) {}
  }

  @PreAuthorize("hasAuthority('ETUDIANT')")
  Moi moi();
}
