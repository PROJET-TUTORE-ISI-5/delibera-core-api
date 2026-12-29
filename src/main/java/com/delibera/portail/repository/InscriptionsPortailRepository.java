package com.delibera.portail.repository;

import com.delibera.importation.domaine.InscriptionAnnuelle;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Inscriptions lues par le portail (M10), dans l'école courante. */
public interface InscriptionsPortailRepository extends Repository<InscriptionAnnuelle, Long> {

  /** Étudiants inscrits dans un niveau une année, par nom. */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "niveau.cycle"})
  @Query("select i from InscriptionAnnuelle i where i.anneeAcademique.id = :anneeId "
      + "and i.niveau.id = :niveauId order by i.etudiant.nom, i.etudiant.prenom, "
      + "i.etudiant.matricule")
  List<InscriptionAnnuelle> population(Long anneeId, Long niveauId);

  /** Inscriptions d'un étudiant, les plus récentes d'abord. */
  @EntityGraph(attributePaths = {"etudiant", "anneeAcademique", "niveau", "niveau.cycle"})
  @Query("select i from InscriptionAnnuelle i where i.etudiant.id = :etudiantId "
      + "order by i.anneeAcademique.dateDebut desc")
  List<InscriptionAnnuelle> deLEtudiant(Long etudiantId);
}
