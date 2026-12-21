package com.delibera.deliberation.repository;

import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.securite.domaine.QualiteJury;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Membres des jurys (M7), lus pour l'algorithme A8. */
public interface MembreJuryRepository extends Repository<MembreJury, Long> {

  @Query("""
      select m.qualite from MembreJury m
      where m.utilisateurId = :utilisateurId and m.deliberation.id = :deliberationId""")
  Optional<QualiteJury> qualite(@Param("utilisateurId") Long utilisateurId,
      @Param("deliberationId") Long deliberationId);
}
