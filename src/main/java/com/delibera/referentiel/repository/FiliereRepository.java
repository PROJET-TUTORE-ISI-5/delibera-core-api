package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Filiere;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Filières de l'école courante (filtre d'isolation), chargées avec leur cycle et, une à une,
 * leurs niveaux.
 * Réservé au module M3.
 */
public interface FiliereRepository extends JpaRepository<Filiere, Long> {

  @Override
  @EntityGraph(attributePaths = {"cycle", "niveaux"})
  Optional<Filiere> findById(Long id);

  @EntityGraph(attributePaths = {"cycle", "niveaux"})
  Optional<Filiere> findByCode(String code);

  // Pas de niveaux dans les pages : une collection chargée par jointure empêche la pagination en
  // base. Ils sont lus ensuite, dans la transaction du service.
  @Override
  @EntityGraph(attributePaths = "cycle")
  Page<Filiere> findAll(Pageable page);

  @EntityGraph(attributePaths = "cycle")
  Page<Filiere> findByCycleId(Long cycleId, Pageable page);

  /** Toutes les filières de l'école, avec leur cycle et leurs niveaux (import, M5). */
  @EntityGraph(attributePaths = {"cycle", "niveaux"})
  @Query("select f from Filiere f")
  List<Filiere> toutes();

  boolean existsByCode(String code);

  boolean existsByCodeAndIdNot(String code, Long id);

  @Query("select count(n) > 0 from Filiere f join f.niveaux n where f.id = :filiereId "
      + "and n.id = :niveauId")
  boolean couvre(Long filiereId, Long niveauId);
}
