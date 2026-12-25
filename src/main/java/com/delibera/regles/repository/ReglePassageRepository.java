package com.delibera.regles.repository;

import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.StatutVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Versions des règles de passage de l'école courante (filtre d'isolation). */
public interface ReglePassageRepository extends JpaRepository<ReglePassage, Long> {

  @Override
  Optional<ReglePassage> findById(Long id);

  /** Avec la portée de chaque version ; les conditions sont chargées par lots. */
  @Override
  @EntityGraph(attributePaths = {"niveau", "filiere", "specialite"})
  Page<ReglePassage> findAll(Pageable page);

  /** Versions d'une règle, de la plus récente à la plus ancienne. */
  List<ReglePassage> findByCodeOrderByVersionDesc(String code);

  /** Versions qui partent d'un niveau, pour retrouver celles de même portée. */
  List<ReglePassage> findByNiveauIdAndStatut(Long niveauId, StatutVersion statut);

  boolean existsByCode(String code);

  boolean existsByCodeAndIdNot(String code, Long id);

  boolean existsByCodeAndStatut(String code, StatutVersion statut);

  @Query("select max(r.version) from ReglePassage r where r.code = :code")
  Integer versionMax(String code);

  /** Délibérations qui ont figé cette version : séance ouverte ou au-delà (décision 0041). */
  @Query(value = "select count(*) from deliberation_regle dr join deliberation d "
      + "on d.id = dr.deliberation_id where dr.regle_passage_id = :regleId "
      + "and d.statut not in ('EN_PREPARATION', 'PRE_DELIBEREE')", nativeQuery = true)
  int deliberationsFigees(Long regleId);
}
