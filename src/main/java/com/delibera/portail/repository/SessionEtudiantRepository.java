package com.delibera.portail.repository;

import com.delibera.portail.domaine.SessionEtudiant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SessionEtudiantRepository extends JpaRepository<SessionEtudiant, Long> {

  Optional<SessionEtudiant> findByEmpreinteJetonRenouvellement(String empreinte);

  /** Ferme les sessions d'un compte : nouveau mot de passe. */
  @Modifying
  @Query("update SessionEtudiant s set s.revoquee = true "
      + "where s.compteId = :compteId and s.revoquee = false")
  int revoquerToutes(Long compteId);
}
