package com.delibera.importation.fixtures;

import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import java.time.LocalDate;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Référentiel fictif en mémoire, avec identifiants, pour les tests unitaires de M5 : cycle ING,
 * niveaux ING1 à ING3, filière TC (ING1, ING2), filière ISI (ING3) et sa spécialité GL, année
 * 2026-2027 ouverte et classe ING1-A (ING1, TC).
 */
public final class ReferentielFictif {

  public final Cycle cycle = avecId(new Cycle("ING", "Cycle ingénieur"), 1L);
  public final Niveau ing1 = avecId(new Niveau("ING1", 1, "Ingénieur 1", false, cycle), 11L);
  public final Niveau ing2 = avecId(new Niveau("ING2", 2, "Ingénieur 2", false, cycle), 12L);
  public final Niveau ing3 = avecId(new Niveau("ING3", 3, "Ingénieur 3", false, cycle), 13L);
  public final Filiere tc =
      avecId(new Filiere("TC", "Tronc commun", cycle, List.of(ing1, ing2)), 21L);
  public final Filiere isi =
      avecId(new Filiere("ISI", "Systèmes d'information", cycle, List.of(ing3)), 22L);
  public final Specialite gl = avecId(new Specialite("GL", "Génie logiciel", isi), 23L);
  public final AnneeAcademique annee = annee();
  public final Classe ing1A = avecId(new Classe(annee, "ING1-A", ing1, tc, null), 31L);

  private static AnneeAcademique annee() {
    AnneeAcademique annee = new AnneeAcademique("2026-2027", LocalDate.of(2026, 10, 1),
        LocalDate.of(2027, 7, 31));
    annee.ouvrir();
    return avecId(annee, 51L);
  }

  public static <T> T avecId(T entite, Long id) {
    ReflectionTestUtils.setField(entite, "id", id);
    return entite;
  }
}
