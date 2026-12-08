package com.delibera.ecole.repository;

import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.domaine.StatutEcole;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès aux écoles. Réservé au module M2 : les autres modules passent par {@code EcoleService}. */
public interface EcoleRepository extends JpaRepository<Ecole, Long> {

  boolean existsByCode(String code);

  long countByStatut(StatutEcole statut);
}
