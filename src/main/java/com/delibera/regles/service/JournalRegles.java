package com.delibera.regles.service;

import com.delibera.audit.service.AuditService;
import org.springframework.stereotype.Component;

/**
 * Journal des changements de M4 (SPEC, section 12 ; décision du 08/12/2026) : l'état avant et
 * après est celui des vues renvoyées par l'API.
 */
@Component
class JournalRegles {

  static final String REGLE_CREEE = "REGLE_CREEE";
  static final String REGLE_MODIFIEE = "REGLE_MODIFIEE";
  static final String REGLE_NOUVELLE_VERSION = "REGLE_NOUVELLE_VERSION";
  static final String REGLE_ACTIVEE = "REGLE_ACTIVEE";
  static final String REGLE_ARCHIVEE = "REGLE_ARCHIVEE";
  static final String PARAMETRES_CREES = "PARAMETRES_CREES";
  static final String PARAMETRES_MODIFIES = "PARAMETRES_MODIFIES";
  static final String PARAMETRES_NOUVELLE_VERSION = "PARAMETRES_NOUVELLE_VERSION";
  static final String PARAMETRES_ACTIVES = "PARAMETRES_ACTIVES";
  static final String PARAMETRES_ARCHIVES = "PARAMETRES_ARCHIVES";

  private final AuditService audit;

  JournalRegles(AuditService audit) {
    this.audit = audit;
  }

  void regle(String action, Long id, Object avant, Object apres) {
    audit.journaliser(action, "ReglePassage", id, avant, apres);
  }

  void parametres(String action, Long id, Object avant, Object apres) {
    audit.journaliser(action, "ParametreDeliberation", id, avant, apres);
  }
}
