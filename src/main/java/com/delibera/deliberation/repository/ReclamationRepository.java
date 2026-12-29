package com.delibera.deliberation.repository;

import com.delibera.deliberation.domaine.Reclamation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Réclamations (M7). */
public interface ReclamationRepository extends JpaRepository<Reclamation, Long> {

  /** Réclamations d'une délibération, les plus récentes d'abord, avec l'étudiant et l'EC. */
  @EntityGraph(attributePaths = {"inscriptionAnnuelle", "inscriptionAnnuelle.etudiant",
      "resultatEC", "resultatEC.inscriptionPedagogique",
      "resultatEC.inscriptionPedagogique.enseignement",
      "resultatEC.inscriptionPedagogique.enseignement.ec"})
  @Query("""
      select r from Reclamation r
      where r.deliberation.id = :deliberationId
      order by r.dateDepot desc, r.id desc""")
  List<Reclamation> deLaDeliberation(@Param("deliberationId") Long deliberationId);

  /** Réclamations d'un étudiant, les plus récentes d'abord (portail, décision 0048). */
  @Query("select r from Reclamation r where r.inscriptionAnnuelle.etudiant.id = :etudiantId "
      + "order by r.dateDepot desc, r.id desc")
  List<Reclamation> deLEtudiant(@Param("etudiantId") Long etudiantId);

  @EntityGraph(attributePaths = {"deliberation", "inscriptionAnnuelle",
      "inscriptionAnnuelle.etudiant", "resultatEC", "resultatEC.inscriptionPedagogique",
      "resultatEC.inscriptionPedagogique.enseignement",
      "resultatEC.inscriptionPedagogique.enseignement.ec"})
  @Query("select r from Reclamation r where r.id = :id")
  Optional<Reclamation> trouver(@Param("id") Long id);

  /** Dernière réclamation qui a rouvert la délibération (décision 0033), avec l'étudiant. */
  @EntityGraph(attributePaths = {"inscriptionAnnuelle", "inscriptionAnnuelle.etudiant"})
  Optional<Reclamation>
      findFirstByDeliberationIdAndDateReouvertureIsNotNullOrderByDateReouvertureDescIdDesc(
          Long deliberationId);

  /** Nombre de réclamations de l'école dont le numéro commence ainsi (numérotation). */
  long countByNumeroStartingWith(String prefixe);
}
