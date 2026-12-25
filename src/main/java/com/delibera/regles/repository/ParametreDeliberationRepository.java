package com.delibera.regles.repository;

import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.StatutVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Jeux de paramètres de délibération de l'école courante (filtre d'isolation). */
public interface ParametreDeliberationRepository
    extends JpaRepository<ParametreDeliberation, Long> {

  @Override
  Optional<ParametreDeliberation> findById(Long id);

  @Override
  @EntityGraph(attributePaths = {"annee", "cycle", "niveau"})
  Page<ParametreDeliberation> findAll(Pageable page);

  /** Jeux d'une année, toutes portées et toutes versions. */
  List<ParametreDeliberation> findByAnneeId(Long anneeId);

  /** Jeux actifs de toutes les années, pour calculer les niveaux couverts (A2). */
  @EntityGraph(attributePaths = {"annee", "cycle", "niveau"})
  List<ParametreDeliberation> findByStatut(StatutVersion statut);

  List<ParametreDeliberation> findByAnneeIdAndStatut(Long anneeId, StatutVersion statut);

  /**
   * Délibérations qui ont figé ce jeu : séance ouverte ou au-delà (décision 0041). En SQL, pour
   * ne pas dépendre des entités de M7.
   */
  @Query(value = "select count(*) from deliberation where parametre_deliberation_id = :jeuId "
      + "and statut not in ('EN_PREPARATION', 'PRE_DELIBEREE')", nativeQuery = true)
  int deliberationsFigees(Long jeuId);
}
