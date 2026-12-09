package com.delibera.audit.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.audit.service.VuesAudit.ActionVue;
import org.junit.jupiter.api.Test;

/** Libellés et catégories des actions (SPEC, section 8). */
class CatalogueActionsTest {

  @Test
  void uneActionConnueALibelleEtCategorieDuSpec() {
    assertThat(CatalogueActions.decrire("REFUS_ACCES"))
        .isEqualTo(new ActionVue("REFUS_ACCES", "Refus d'accès", CategorieAction.SECURITE));
    assertThat(CatalogueActions.decrire("NOTE_REMPLACEE").categorie())
        .isEqualTo(CategorieAction.NOTE);
    assertThat(CatalogueActions.decrire("DECISION_JURY").categorie())
        .isEqualTo(CategorieAction.DELIBERATION);
  }

  @Test
  void uneActionDuReferentielSAccordeAvecSonObjet() {
    assertThat(CatalogueActions.decrire("REFERENTIEL_CLASSE_CREATION").libelle())
        .isEqualTo("Classe créée");
    assertThat(CatalogueActions.decrire("REFERENTIEL_CYCLE_MODIFICATION").libelle())
        .isEqualTo("Cycle modifié");
    assertThat(CatalogueActions.decrire("REFERENTIEL_ANNEE_CLOTURE").libelle())
        .isEqualTo("Année académique clôturée");
  }

  @Test
  void unCodeInconnuSAfficheTelQuelEnAutre() {
    assertThat(CatalogueActions.decrire("ACTION_FUTURE"))
        .isEqualTo(new ActionVue("ACTION_FUTURE", "ACTION_FUTURE", CategorieAction.AUTRE));
    assertThat(CatalogueActions.decrire("REFERENTIEL_CLASSE_INCONNUE").libelle())
        .isEqualTo("REFERENTIEL_CLASSE_INCONNUE");
    assertThat(CatalogueActions.decrire("REFERENTIEL_X").libelle()).isEqualTo("REFERENTIEL_X");
  }

  @Test
  void laListeDuFiltreContientChaqueCodeUneFois() {
    assertThat(CatalogueActions.toutes()).extracting(ActionVue::code)
        .doesNotHaveDuplicates()
        .contains("JOURNAL_EXPORTE", "REFERENTIEL_MAQUETTE_SUPPRESSION",
            "REFERENTIEL_ANNEE_ARCHIVAGE", "REGLE_ACTIVEE")
        .doesNotContain("REFERENTIEL_CLASSE_SUPPRESSION");
  }
}
