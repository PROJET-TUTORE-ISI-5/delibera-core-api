package com.delibera.deliberation.repository;

import com.delibera.deliberation.domaine.DecisionJury;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Décisions du jury (M7). */
public interface DecisionJuryRepository extends JpaRepository<DecisionJury, Long> {

  @EntityGraph(attributePaths = {"membre", "uesExigees", "uesExigees.ue"})
  Optional<DecisionJury> findByPropositionId(Long propositionId);

  @EntityGraph(attributePaths = {"membre", "uesExigees", "uesExigees.ue"})
  List<DecisionJury> findByPropositionIdIn(Collection<Long> propositionIds);

  @Query("select count(d) > 0 from DecisionJury d where d.membre.id in :membreIds")
  boolean existePourMembres(@Param("membreIds") Collection<Long> membreIds);
}
