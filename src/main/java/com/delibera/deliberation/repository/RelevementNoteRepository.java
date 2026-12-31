package com.delibera.deliberation.repository;

import com.delibera.deliberation.domaine.RelevementNote;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Relèvements de notes (M7). */
public interface RelevementNoteRepository extends JpaRepository<RelevementNote, Long> {

  /** Relèvements d'un étudiant dans une délibération, du plus ancien au plus récent. */
  @EntityGraph(attributePaths = {"membre", "inscriptionPedagogique",
      "inscriptionPedagogique.enseignement", "inscriptionPedagogique.enseignement.ec"})
  @Query("""
      select r from RelevementNote r
      where r.deliberation.id = :deliberationId
        and r.inscriptionPedagogique.inscriptionAnnuelle.id = :inscriptionAnnuelleId
      order by r.dateRelevement, r.id""")
  List<RelevementNote> deLEtudiant(@Param("deliberationId") Long deliberationId,
      @Param("inscriptionAnnuelleId") Long inscriptionAnnuelleId);

  /** Relèvements d'une délibération, avec l'étudiant (annexe du PV). */
  @EntityGraph(attributePaths = {"membre", "inscriptionPedagogique",
      "inscriptionPedagogique.enseignement", "inscriptionPedagogique.enseignement.ec",
      "inscriptionPedagogique.inscriptionAnnuelle",
      "inscriptionPedagogique.inscriptionAnnuelle.etudiant"})
  @Query("""
      select r from RelevementNote r
      where r.deliberation.id = :deliberationId
      order by r.dateRelevement, r.id""")
  List<RelevementNote> deLaDeliberation(@Param("deliberationId") Long deliberationId);

  @Query("select count(r) > 0 from RelevementNote r where r.membre.id in :membreIds")
  boolean existePourMembres(@Param("membreIds") Collection<Long> membreIds);

  /** Étudiants (inscription annuelle) ayant plus de {@code seuil} relèvements (décision 0046). */
  @Query("""
      select r.inscriptionPedagogique.inscriptionAnnuelle.id from RelevementNote r
      where r.deliberation.id = :deliberationId
      group by r.inscriptionPedagogique.inscriptionAnnuelle.id
      having count(r) > :seuil""")
  List<Long> etudiantsAuDela(@Param("deliberationId") Long deliberationId,
      @Param("seuil") long seuil);
}
