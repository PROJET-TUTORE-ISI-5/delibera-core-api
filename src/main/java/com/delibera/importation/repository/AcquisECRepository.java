package com.delibera.importation.repository;

import com.delibera.importation.domaine.AcquisEC;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Acquis des étudiants de l'école courante (filtre d'isolation). Réservé au module M5. */
public interface AcquisECRepository extends JpaRepository<AcquisEC, Long> {

  /** Couples « étudiant|EC » déjà crédités, parmi ces étudiants. */
  @Query("select concat(a.etudiant.id, '|', a.ec.id) from AcquisEC a "
      + "where a.etudiant.id in :etudiantIds")
  List<String> couples(Collection<Long> etudiantIds);

  /** Acquis accordés par une délibération, avec l'étudiant et l'EC. */
  @EntityGraph(attributePaths = {"etudiant", "ec"})
  List<AcquisEC> findByDeliberationId(Long deliberationId);

  /** Acquis de ces étudiants, avec leur EC et leur année. */
  @EntityGraph(attributePaths = {"etudiant", "ec", "anneeAcademique"})
  List<AcquisEC> findByEtudiantIdIn(Collection<Long> etudiantIds);
}
