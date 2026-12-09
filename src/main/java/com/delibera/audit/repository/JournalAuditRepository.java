package com.delibera.audit.repository;

import com.delibera.audit.domaine.JournalAudit;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * Journal d'audit. Volontairement limité à l'ajout : aucune méthode de modification ni de
 * suppression (BNF03). Lectures : agrégats de la console de la plateforme (CU15) et recherche
 * filtrée de CU11 ({@link RechercheJournal}).
 */
public interface JournalAuditRepository extends Repository<JournalAudit, Long>, RechercheJournal {

  JournalAudit save(JournalAudit entree);

  Optional<JournalAudit> findById(Long id);

  /** {@code [ecoleId, annee, mois, nombre]} pour une action, depuis un instant UTC (CU15). */
  @Query(value = """
      select ecole_id, extract(year from date_action), extract(month from date_action), count(*)
      from journal_audit
      where action = :action and ecole_id is not null and date_action >= :depuis
      group by 1, 2, 3
      """, nativeQuery = true)
  List<Object[]> compterParEcoleEtMois(String action, LocalDateTime depuis);

  long countByActionAndEcoleIdAndDateActionGreaterThanEqual(String action, Long ecoleId,
      LocalDateTime depuis);

  List<JournalAudit> findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
      String entite, Long entiteId, String prefixeAction);
}
