package com.delibera.securite.repository;

import com.delibera.securite.domaine.AffectationRole;
import org.springframework.data.jpa.repository.JpaRepository;

/** Affectations de rôles. Elles se créent et se retirent par l'utilisateur (composition). */
public interface AffectationRoleRepository extends JpaRepository<AffectationRole, Long> {

  /** Un rôle encore attribué ne se supprime pas (CU16). */
  boolean existsByRoleId(Long roleId);
}
