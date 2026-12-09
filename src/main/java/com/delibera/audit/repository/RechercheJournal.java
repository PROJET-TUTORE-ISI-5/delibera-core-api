package com.delibera.audit.repository;

import com.delibera.audit.domaine.JournalAudit;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Recherche filtrée dans le journal (CU11), du plus récent au plus ancien. Lecture seule. */
public interface RechercheJournal {

  /** Une page d'entrées ; le tri de {@code page} est ignoré. */
  Page<JournalAudit> rechercher(CriteresJournal criteres, Pageable page);

  /** Toutes les entrées, pour l'export. */
  List<JournalAudit> toutes(CriteresJournal criteres);
}
