package com.delibera.regles.service;

import static com.delibera.regles.domaine.OperateurComparaison.SUP_EGAL;
import static com.delibera.regles.fixtures.ReferentielFictif.avecId;
import static com.delibera.regles.fixtures.ReferentielFictif.credits;
import static com.delibera.regles.fixtures.ReferentielFictif.reglages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.fixtures.ReferentielFictif;
import com.delibera.regles.repository.ParametreDeliberationRepository;
import com.delibera.regles.repository.ReglePassageRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Algorithme A2 (SPEC, sections 8 et 13). */
class ResolutionServiceImplTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private ParametreDeliberationRepository jeux;
  private ReglePassageRepository regles;
  private ResolutionServiceImpl service;

  @BeforeEach
  void preparer() {
    jeux = mock(ParametreDeliberationRepository.class);
    regles = mock(ReglePassageRepository.class);
    ReferentielService referentiel = mock(ReferentielService.class);
    when(referentiel.niveauParId(13L)).thenReturn(ref.ing3);
    service = new ResolutionServiceImpl(jeux, regles, referentiel);
  }

  @Test
  void laRegleDeSpecialiteLEmporteSurCelleDeFiliereQuiLEmporteSurLaRegleGenerale() {
    // Étant donné trois règles actives en Ing 3 : générale, ISI, ISI-GL
    ReglePassage generale = regle(1L, null, null);
    ReglePassage isi = regle(2L, ref.isi, null);
    ReglePassage gl = regle(3L, ref.isi, ref.gl);
    when(regles.findByNiveauIdAndStatut(13L, StatutVersion.ACTIVE))
        .thenReturn(List.of(generale, isi, gl));

    // Alors un étudiant de GL reçoit la règle de GL ; d'ISI sans spécialité, celle d'ISI ;
    // d'une autre filière, la règle générale
    assertThat(service.regleApplicable(13L, 42L, 51L)).contains(gl);
    assertThat(service.regleApplicable(13L, 42L, null)).contains(isi);
    assertThat(service.regleApplicable(13L, 99L, null)).contains(generale);
  }

  @Test
  void sansRegleGeneraleUnEtudiantSansReglePropreEstBloque() {
    when(regles.findByNiveauIdAndStatut(13L, StatutVersion.ACTIVE))
        .thenReturn(List.of(regle(2L, ref.isi, null)));

    assertThat(service.regleApplicable(13L, null, null)).isEmpty();
  }

  @Test
  void leJeuLePlusPrecisSApplique() {
    ParametreDeliberation ecole = avecId(new ParametreDeliberation(ref.annee,
        PorteeParametres.ECOLE, null, null, reglages("10", "7")), 1L);
    ParametreDeliberation cycle = avecId(new ParametreDeliberation(ref.annee,
        PorteeParametres.CYCLE, ref.ing, null, reglages("10", "7")), 2L);
    when(jeux.findByAnneeIdAndStatut(2L, StatutVersion.ACTIVE)).thenReturn(List.of(ecole, cycle));

    assertThat(service.parametresApplicables(2L, 13L)).isSameAs(cycle);
  }

  @Test
  void aucunParametreActifEstSignale() {
    when(jeux.findByAnneeIdAndStatut(2L, StatutVersion.ACTIVE)).thenReturn(List.of());

    assertThatThrownBy(() -> service.parametresApplicables(2L, 13L))
        .extracting("code").isEqualTo(ResolutionService.AUCUN_PARAMETRE_ACTIF);
  }

  private ReglePassage regle(Long id, Filiere filiere, Specialite specialite) {
    return avecId(new ReglePassage("R" + id, "Règle", ref.ing3, filiere, specialite,
        LocalDate.of(2026, 10, 1), OperateurLogique.ET,
        List.of(credits(1, SUP_EGAL, 45, false, null))), id);
  }
}
