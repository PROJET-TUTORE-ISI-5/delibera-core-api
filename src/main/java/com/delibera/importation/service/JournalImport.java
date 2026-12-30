package com.delibera.importation.service;

import com.delibera.audit.service.AuditService;
import com.delibera.importation.service.VuesImport.ImportVue;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Journal des imports (SPEC M5, section 11 ; BNF03). L'état journalisé est la vue de l'import :
 * métadonnées seulement, jamais le contenu du fichier ni une note.
 */
@Component
class JournalImport {

  static final String IMPORT_ANALYSE = "IMPORT_ANALYSE";
  static final String IMPORT_VALIDE = "IMPORT_VALIDE";
  static final String IMPORT_CORRIGE = "IMPORT_CORRIGE";

  private static final String ENTITE = "ImportFichier";

  private final AuditService audit;

  JournalImport(AuditService audit) {
    this.audit = audit;
  }

  void analyse(ImportVue vue) {
    audit.journaliser(IMPORT_ANALYSE, ENTITE, vue.id(), null, vue);
  }

  /**
   * Cellules corrigées dans l'aperçu (décision 0049) : leur position seulement, jamais leur
   * valeur, qui peut être une note.
   */
  void corrige(ImportVue vue, List<CelluleCorrigee> cellules) {
    audit.journaliser(IMPORT_CORRIGE, ENTITE, vue.id(), null,
        new Corrections(vue.nomFichier(), cellules, vue.nbCorrections()));
  }

  /** Position d'une cellule corrigée : ligne du fichier et en-tête de sa colonne. */
  record CelluleCorrigee(int ligne, String colonne) {}

  private record Corrections(String nomFichier, List<CelluleCorrigee> cellules,
      int nbCorrections) {}

  void valide(ImportVue avant, ImportVue apres) {
    audit.journaliser(IMPORT_VALIDE, ENTITE, apres.id(), avant, apres);
  }
}
