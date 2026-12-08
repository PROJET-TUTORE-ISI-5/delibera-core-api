package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.UE;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Catalogue des UE de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface UERepository extends JpaRepository<UE, Long> {

  boolean existsByCodeUE(String codeUE);

  boolean existsByCodeUEAndIdNot(String codeUE, Long id);

  Optional<UE> findByCodeUE(String codeUE);
}
