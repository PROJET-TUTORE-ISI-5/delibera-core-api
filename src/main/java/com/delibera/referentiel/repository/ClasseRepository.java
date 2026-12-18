package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Classe;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Classes de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface ClasseRepository extends JpaRepository<Classe, Long> {

  @Override
  @EntityGraph(attributePaths = {"anneeAcademique", "niveau", "filiere", "specialite"})
  Optional<Classe> findById(Long id);

  @EntityGraph(attributePaths = {"anneeAcademique", "niveau", "filiere", "specialite"})
  @Query("select c from Classe c where (:anneeId is null or c.anneeAcademique.id = :anneeId) "
      + "and (:niveauId is null or c.niveau.id = :niveauId)")
  Page<Classe> rechercher(Long anneeId, Long niveauId, Pageable page);

  /** Classes d'une année, avec ce qu'il faut pour contrôler une inscription (import, M5). */
  @EntityGraph(attributePaths = {"anneeAcademique", "niveau", "filiere", "specialite"})
  List<Classe> findByAnneeAcademiqueId(Long anneeId);

  boolean existsByAnneeAcademiqueIdAndLibelle(Long anneeId, String libelle);

  boolean existsByAnneeAcademiqueIdAndLibelleAndIdNot(Long anneeId, String libelle, Long id);

  /** Une classe relie la filière à l'un de ces niveaux. */
  boolean existsByFiliereIdAndNiveauIdIn(Long filiereId, Collection<Long> niveauIds);
}
