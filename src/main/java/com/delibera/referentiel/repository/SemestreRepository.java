package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Semestre;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/** Semestres de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface SemestreRepository extends JpaRepository<Semestre, Long> {

  @Override
  @EntityGraph(attributePaths = "anneeAcademique")
  Optional<Semestre> findById(Long id);

  List<Semestre> findByAnneeAcademiqueIdOrderByRang(Long anneeId);

  boolean existsByAnneeAcademiqueIdAndRang(Long anneeId, int rang);
}
