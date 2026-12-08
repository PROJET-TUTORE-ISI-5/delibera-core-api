package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.AnneeAcademique;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Années académiques de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface AnneeAcademiqueRepository extends JpaRepository<AnneeAcademique, Long> {

  boolean existsByCode(String code);

  Optional<AnneeAcademique> findByCode(String code);
}
