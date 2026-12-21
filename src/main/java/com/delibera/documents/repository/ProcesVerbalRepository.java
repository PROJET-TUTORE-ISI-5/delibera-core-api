package com.delibera.documents.repository;

import com.delibera.documents.domaine.ProcesVerbal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Procès-verbaux (M8). */
public interface ProcesVerbalRepository extends JpaRepository<ProcesVerbal, Long> {

  /** Versions du PV d'une délibération, la plus récente d'abord. */
  List<ProcesVerbal> findByDeliberationIdOrderByVersionDesc(Long deliberationId);

  Optional<ProcesVerbal> findFirstByDeliberationIdOrderByVersionDesc(Long deliberationId);

  /** Numéros déjà attribués dans l'école avec ce préfixe (filtre de l'école actif). */
  @Query("select count(distinct p.numero) from ProcesVerbal p where p.numero like :prefixe%")
  long numerosAvecPrefixe(@Param("prefixe") String prefixe);
}
