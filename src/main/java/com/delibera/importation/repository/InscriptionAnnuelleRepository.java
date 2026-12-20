package com.delibera.importation.repository;

import com.delibera.importation.domaine.InscriptionAnnuelle;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Inscriptions annuelles de l'école courante (filtre d'isolation). Réservé au module M5. */
public interface InscriptionAnnuelleRepository extends JpaRepository<InscriptionAnnuelle, Long> {

  /** Matricules, parmi ceux donnés, des étudiants déjà inscrits pour l'année. */
  @Query("select i.etudiant.matricule from InscriptionAnnuelle i "
      + "where i.anneeAcademique.id = :anneeId and i.etudiant.matricule in :matricules")
  List<String> matriculesInscrits(Long anneeId, Collection<String> matricules);

  /** Inscriptions de l'année de ces étudiants, avec leur placement (import, lot 3). */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "niveau.cycle",
      "filiere", "specialite"})
  @Query("select i from InscriptionAnnuelle i "
      + "where i.anneeAcademique.id = :anneeId and i.etudiant.matricule in :matricules")
  List<InscriptionAnnuelle> deMatricules(Long anneeId, Collection<String> matricules);

  /** Population d'une année et d'un niveau, avec tout ce qu'affiche la liste. */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "filiere",
      "specialite", "classe"})
  @Query(value = "select i from InscriptionAnnuelle i "
      + "where i.anneeAcademique.id = :anneeId and i.niveau.id = :niveauId",
      countQuery = "select count(i) from InscriptionAnnuelle i "
          + "where i.anneeAcademique.id = :anneeId and i.niveau.id = :niveauId")
  Page<InscriptionAnnuelle> rechercher(Long anneeId, Long niveauId, Pageable page);

  /** Population complète d'une année et d'un niveau, pour le calcul (M6, M7). */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "niveau.cycle",
      "filiere", "specialite", "classe"})
  @Query("select i from InscriptionAnnuelle i "
      + "where i.anneeAcademique.id = :anneeId and i.niveau.id = :niveauId")
  List<InscriptionAnnuelle> population(Long anneeId, Long niveauId);

  /** Inscriptions d'un étudiant, les plus récentes d'abord (fiche de l'étudiant). */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "filiere",
      "specialite", "classe"})
  List<InscriptionAnnuelle> findByEtudiantIdOrderByAnneeAcademiqueDateDebutDesc(Long etudiantId);
}
