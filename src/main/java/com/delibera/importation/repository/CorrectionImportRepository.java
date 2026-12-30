package com.delibera.importation.repository;

import com.delibera.importation.domaine.CorrectionImport;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Corrections des aperçus de l'école courante (décision 0049). */
public interface CorrectionImportRepository extends JpaRepository<CorrectionImport, Long> {

  List<CorrectionImport> findByImportIdOrderByLigneAscColonneAsc(Long importId);

  /** Efface les corrections d'un import, avec son contenu, à la validation. */
  @Modifying
  @Query("delete from CorrectionImport c where c.importId = :importId")
  int supprimerDe(@Param("importId") Long importId);
}
