package com.delibera.importation.repository;

import com.delibera.importation.domaine.Etudiant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Étudiants de l'école courante (filtre d'isolation). Réservé au module M5. */
public interface EtudiantRepository extends JpaRepository<Etudiant, Long> {

  /** Étudiants déjà connus parmi ces matricules (rattachement des lignes d'un fichier). */
  List<Etudiant> findByMatriculeIn(Collection<String> matricules);

  /** Recherche sur le matricule, le nom ou le prénom, sans tenir compte de la casse. */
  @Query("select e from Etudiant e where :texte is null "
      + "or lower(e.matricule) like lower(concat('%', :texte, '%')) "
      + "or lower(e.nom) like lower(concat('%', :texte, '%')) "
      + "or lower(e.prenom) like lower(concat('%', :texte, '%'))")
  Page<Etudiant> rechercher(String texte, Pageable page);
}
