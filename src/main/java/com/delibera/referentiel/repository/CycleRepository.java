package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Cycle;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Cycles de l'école courante : le filtre d'isolation s'applique à toutes les requêtes, y compris
 * les chargements par identifiant. Réservé au module M3.
 */
public interface CycleRepository extends JpaRepository<Cycle, Long> {

  boolean existsByCode(String code);

  boolean existsByCodeAndIdNot(String code, Long id);
}
