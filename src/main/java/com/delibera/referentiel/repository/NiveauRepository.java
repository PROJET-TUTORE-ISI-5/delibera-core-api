package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.Niveau;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Niveaux de l'école courante : le filtre d'isolation s'applique à toutes les requêtes, y compris
 * les chargements par identifiant. Les lectures chargent aussi le cycle et le niveau suivant, que
 * les réponses de l'API affichent. Réservé au module M3.
 */
public interface NiveauRepository extends JpaRepository<Niveau, Long> {

  @Override
  @EntityGraph(attributePaths = {"cycle", "niveauSuivant"})
  Optional<Niveau> findById(Long id);

  @Override
  @EntityGraph(attributePaths = {"cycle", "niveauSuivant"})
  Page<Niveau> findAll(Pageable page);

  @EntityGraph(attributePaths = {"cycle", "niveauSuivant"})
  Page<Niveau> findByCycleId(Long cycleId, Pageable page);

  @EntityGraph(attributePaths = {"cycle", "niveauSuivant"})
  Optional<Niveau> findByCode(String code);

  boolean existsByCode(String code);

  boolean existsByCodeAndIdNot(String code, Long id);

  /** Niveau qui précède déjà le niveau donné, s'il y en a un. */
  Optional<Niveau> findByNiveauSuivantId(Long niveauSuivantId);
}
