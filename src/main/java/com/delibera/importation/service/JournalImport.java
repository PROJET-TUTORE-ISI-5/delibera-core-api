package com.delibera.importation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.importation.service.VuesImport.ImportVue;
import org.springframework.stereotype.Component;

/**
 * Journal des imports (SPEC M5, section 11 ; BNF03). L'état journalisé est la vue de l'import :
 * métadonnées seulement, jamais le contenu du fichier ni une note.
 */
@Component
class JournalImport {

  static final String IMPORT_ANALYSE = "IMPORT_ANALYSE";
  static final String IMPORT_VALIDE = "IMPORT_VALIDE";

  private static final String ENTITE = "ImportFichier";

  private final AuditService audit;

  JournalImport(AuditService audit) {
    this.audit = audit;
  }

  void analyse(ImportVue vue) {
    audit.journaliser(IMPORT_ANALYSE, ENTITE, vue.id(), null, vue);
  }

  void valide(ImportVue avant, ImportVue apres) {
    audit.journaliser(IMPORT_VALIDE, ENTITE, apres.id(), avant, apres);
  }
}
