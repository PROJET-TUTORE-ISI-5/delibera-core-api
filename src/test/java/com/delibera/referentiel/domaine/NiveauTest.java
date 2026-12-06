package com.delibera.referentiel.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class NiveauTest {

  @Test
  void unNiveauPeutPointerVersUnAutreCycle() {
    Cycle licence = new Cycle("L", "Licence");
    Cycle master = new Cycle("M", "Master");
    Niveau l3 = new Niveau("L3", 3, "Licence 3", true, licence);
    Niveau m1 = new Niveau("M1", 1, "Master 1", false, master);

    l3.definirNiveauSuivant(m1);

    assertThat(l3.getNiveauSuivant()).isSameAs(m1);
    assertThat(l3.isDiplomant()).isTrue();
  }

  @Test
  void unNiveauNePeutPasEtreSonPropreSuivant() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    Niveau ing5 = new Niveau("ING5", 5, "Ing 5", true, cycle);

    assertThatThrownBy(() -> ing5.definirNiveauSuivant(ing5))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Niveau.CHAINE_NIVEAUX_EN_BOUCLE);
  }

  @Test
  void uneChaineQuiRevientSurElleMemeEstRefusee() throws Exception {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    Niveau ing1 = new Niveau("ING1", 1, "Ing 1", false, cycle);
    Niveau ing2 = new Niveau("ING2", 2, "Ing 2", false, cycle);
    Niveau ing3 = new Niveau("ING3", 3, "Ing 3", false, cycle);
    fixerId(ing1, 1L);
    fixerId(ing2, 2L);
    fixerId(ing3, 3L);
    ing1.definirNiveauSuivant(ing2);
    ing2.definirNiveauSuivant(ing3);

    assertThatThrownBy(() -> ing3.definirNiveauSuivant(ing1))
        .isInstanceOf(RegleMetierException.class)
        .hasFieldOrPropertyWithValue("code", Niveau.CHAINE_NIVEAUX_EN_BOUCLE);
  }

  @Test
  void retirerLeNiveauSuivantEstAutorise() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    Niveau ing4 = new Niveau("ING4", 4, "Ing 4", false, cycle);
    Niveau ing5 = new Niveau("ING5", 5, "Ing 5", true, cycle);
    ing4.definirNiveauSuivant(ing5);

    ing4.definirNiveauSuivant(null);

    assertThat(ing4.getNiveauSuivant()).isNull();
  }

  private static void fixerId(EntiteBase entite, Long id) throws Exception {
    Field champ = EntiteBase.class.getDeclaredField("id");
    champ.setAccessible(true);
    champ.set(entite, id);
  }
}
