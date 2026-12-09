package com.delibera.audit.service;

import com.delibera.audit.service.VuesAudit.ActionVue;
import com.delibera.audit.service.VuesAudit.DetailEntreeAudit;
import com.delibera.audit.service.VuesAudit.EntreeAudit;
import com.delibera.audit.service.VuesAudit.FichierExport;
import com.delibera.audit.service.VuesAudit.FiltreAudit;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Consultation du journal d'audit (CU11), en lecture seule. Permission : {@code AUDIT_CONSULTER}.
 * Seules les entrées de l'école de l'utilisateur sont visibles ; un compte sans école ne voit que
 * les entrées sans école.
 */
public interface ConsultationJournal {

  /** Entrées filtrées, 50 par page, de la plus récente à la plus ancienne. */
  @PreAuthorize("hasAuthority('AUDIT_CONSULTER')")
  Page<EntreeAudit> rechercher(FiltreAudit filtre, int page);

  /** Une entrée, ses valeurs avant et après, et l'historique de l'objet visé. */
  @PreAuthorize("hasAuthority('AUDIT_CONSULTER')")
  DetailEntreeAudit lire(Long entreeId);

  /** Codes, libellés et catégories des actions connues. */
  @PreAuthorize("hasAuthority('AUDIT_CONSULTER')")
  List<ActionVue> actions();

  /** Classeur XLSX des entrées filtrées ; l'export est lui-même journalisé. */
  @PreAuthorize("hasAuthority('AUDIT_CONSULTER')")
  FichierExport exporter(FiltreAudit filtre);
}
