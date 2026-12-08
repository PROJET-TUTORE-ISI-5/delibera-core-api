package com.delibera.audit.service;

import com.delibera.audit.repository.JournalAuditRepository;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link StatistiquesAudit}. */
@Service
@Transactional(readOnly = true)
class StatistiquesAuditImpl implements StatistiquesAudit {

  private static final String CONNEXION_REUSSIE = "CONNEXION_REUSSIE";

  private final JournalAuditRepository journal;

  StatistiquesAuditImpl(JournalAuditRepository journal) {
    this.journal = journal;
  }

  @Override
  public Map<Long, Map<YearMonth, Long>> connexionsParEcoleEtMois(LocalDateTime depuis) {
    Map<Long, Map<YearMonth, Long>> resultat = new HashMap<>();
    for (Object[] ligne : journal.compterParEcoleEtMois(CONNEXION_REUSSIE, depuis)) {
      Long ecoleId = ((Number) ligne[0]).longValue();
      YearMonth mois = YearMonth.of(((Number) ligne[1]).intValue(),
          ((Number) ligne[2]).intValue());
      resultat.computeIfAbsent(ecoleId, k -> new TreeMap<>())
          .put(mois, ((Number) ligne[3]).longValue());
    }
    return resultat;
  }

  @Override
  public long connexions(Long ecoleId, LocalDateTime depuis) {
    return journal.countByActionAndEcoleIdAndDateActionGreaterThanEqual(CONNEXION_REUSSIE,
        ecoleId, depuis);
  }

  @Override
  public List<EntreeHistorique> historique(String entite, Long entiteId, String prefixeAction) {
    return journal.findByEntiteAndEntiteIdAndActionStartingWithOrderByDateActionDescIdDesc(
            entite, entiteId, prefixeAction).stream()
        .map(e -> new EntreeHistorique(e.getAction(), e.getDateAction().toInstant(ZoneOffset.UTC),
            e.getUtilisateurId(), e.getResume(), e.getMotif()))
        .toList();
  }
}
