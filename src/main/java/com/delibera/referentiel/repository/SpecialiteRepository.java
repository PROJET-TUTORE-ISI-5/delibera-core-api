package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Specialite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Spécialités de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface SpecialiteRepository extends JpaRepository<Specialite, Long> {

  @Override
  @EntityGraph(attributePaths = "filiere")
  Optional<Specialite> findById(Long id);

  @Override
  @EntityGraph(attributePaths = "filiere")
  Page<Specialite> findAll(Pageable page);

  @EntityGraph(attributePaths = "filiere")
  Page<Specialite> findByFiliereId(Long filiereId, Pageable page);

  /** Toutes les spécialités de l'école, avec leur filière (import, M5). */
  @EntityGraph(attributePaths = "filiere")
  @Query("select s from Specialite s")
  List<Specialite> toutes();

  boolean existsByCode(String code);

  boolean existsByCodeAndIdNot(String code, Long id);
}
