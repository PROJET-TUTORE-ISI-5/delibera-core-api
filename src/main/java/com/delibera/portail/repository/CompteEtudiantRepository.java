package com.delibera.portail.repository;

import com.delibera.portail.domaine.CompteEtudiant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Comptes des étudiants de l'école courante (filtre d'école). */
public interface CompteEtudiantRepository extends JpaRepository<CompteEtudiant, Long> {

  Optional<CompteEtudiant> findByEtudiantId(Long etudiantId);

  List<CompteEtudiant> findByEtudiantIdIn(Collection<Long> etudiantIds);

  /** Compte d'un matricule de l'école courante. */
  @Query("select c from CompteEtudiant c, Etudiant e "
      + "where e.id = c.etudiantId and e.matricule = :matricule")
  Optional<CompteEtudiant> deMatricule(String matricule);
}
