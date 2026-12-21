package com.delibera.calcul.repository;

import com.delibera.calcul.domaine.Dette;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Dettes (M6), lues par {@code SituationService} seul. */
public interface DetteRepository extends Repository<Dette, Long> {

  /** Dettes des situations en vigueur de ces étudiants dans ces délibérations. */
  @Query("""
      select d from Dette d
        join fetch d.situation s
        join fetch s.inscriptionAnnuelle ia
        join fetch ia.etudiant
        join fetch d.ec
        join fetch d.niveauOrigine
        join fetch d.anneeOrigine
      where s.enVigueur = true
        and s.deliberationId in :deliberationIds
        and ia.etudiant.id in :etudiantIds""")
  List<Dette> enVigueur(@Param("deliberationIds") Collection<Long> deliberationIds,
      @Param("etudiantIds") Collection<Long> etudiantIds);
}
