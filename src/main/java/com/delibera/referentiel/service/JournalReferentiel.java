package com.delibera.referentiel.service;

import com.delibera.audit.service.AuditService;
import org.springframework.stereotype.Component;

/**
 * Journal des changements du référentiel (SPEC, section 10) : actions
 * {@code REFERENTIEL_<ENTITE>_<ACTION>}, proposition validée le 08/12/2026. L'état avant et après
 * est celui des vues renvoyées par l'API.
 */
@Component
class JournalReferentiel {

  static final String CREATION = "CREATION";
  static final String MODIFICATION = "MODIFICATION";
  static final String SUPPRESSION = "SUPPRESSION";

  private final AuditService audit;

  JournalReferentiel(AuditService audit) {
    this.audit = audit;
  }

  /**
   * @param objet entité du référentiel, par exemple {@code ANNEE} ou {@code MAQUETTE}
   * @param entite nom de la classe journalisée, par exemple {@code AnneeAcademique}
   */
  void ecrire(String objet, String action, String entite, Long id, Object avant, Object apres) {
    audit.journaliser("REFERENTIEL_" + objet + "_" + action, entite, id, avant, apres);
  }
}
