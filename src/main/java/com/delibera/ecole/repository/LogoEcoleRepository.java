package com.delibera.ecole.repository;

import com.delibera.ecole.domaine.LogoEcole;
import java.util.Collection;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Logos des écoles (décision 0034). Réservé au module M2. */
public interface LogoEcoleRepository extends JpaRepository<LogoEcole, Long> {

  /** Écoles de la liste qui ont un logo, sans en lire le contenu. */
  @Query("select l.ecoleId from LogoEcole l where l.ecoleId in :ecoleIds")
  Set<Long> ecolesAvecLogo(Collection<Long> ecoleIds);
}
