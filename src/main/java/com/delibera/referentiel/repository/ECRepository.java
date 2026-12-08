package com.delibera.referentiel.repository;

import com.delibera.referentiel.domaine.EC;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Catalogue des EC de l'école courante (filtre d'isolation). Réservé au module M3. */
public interface ECRepository extends JpaRepository<EC, Long> {

  boolean existsByCodeEC(String codeEC);

  boolean existsByCodeECAndIdNot(String codeEC, Long id);

  Optional<EC> findByCodeEC(String codeEC);
}
