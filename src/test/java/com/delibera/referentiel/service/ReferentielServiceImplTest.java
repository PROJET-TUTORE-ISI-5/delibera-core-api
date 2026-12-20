package com.delibera.referentiel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.repository.AnneeAcademiqueRepository;
import com.delibera.referentiel.repository.ClasseRepository;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.ECRepository;
import com.delibera.referentiel.repository.EvaluationRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.MaquetteUERepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SemestreRepository;
import com.delibera.referentiel.repository.SessionEvaluationRepository;
import com.delibera.referentiel.repository.SpecialiteRepository;
import com.delibera.referentiel.repository.UERepository;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReferentielServiceImplTest {

  private CycleRepository cycles;
  private NiveauRepository niveaux;
  private ReferentielServiceImpl service;

  @BeforeEach
  void preparer() {
    cycles = mock(CycleRepository.class);
    niveaux = mock(NiveauRepository.class);
    service = new ReferentielServiceImpl(cycles, niveaux, mock(AnneeAcademiqueRepository.class),
        mock(FiliereRepository.class), mock(UERepository.class), mock(ECRepository.class),
        mock(MaquetteUERepository.class), mock(SessionEvaluationRepository.class),
        mock(SpecialiteRepository.class), mock(ClasseRepository.class),
        mock(SemestreRepository.class), mock(EvaluationRepository.class));
  }

  @Test
  void cycleInconnuOuAbsentRenvoieVide() {
    when(cycles.findById(99L)).thenReturn(Optional.empty());

    assertThat(service.cycle(99L)).isEmpty();
    assertThat(service.cycle(null)).isEmpty();
  }

  @Test
  void cycleConnuRenvoieUnResume() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    when(cycles.findById(51L)).thenReturn(Optional.of(cycle));

    assertThat(service.cycle(51L)).hasValueSatisfying(resume -> {
      assertThat(resume.code()).isEqualTo("ING");
      assertThat(resume.libelle()).isEqualTo("Ingénieur");
    });
  }

  @Test
  void niveauInconnuOuAbsentRenvoieVide() {
    when(niveaux.findById(99L)).thenReturn(Optional.empty());

    assertThat(service.niveau(99L)).isEmpty();
    assertThat(service.niveau(null)).isEmpty();
  }

  @Test
  void niveauConnuRenvoieUnResumeAvecSonCycle() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    Niveau niveau = new Niveau("ING3", 3, "Ing 3", false, cycle);
    when(niveaux.findById(151L)).thenReturn(Optional.of(niveau));

    assertThat(service.niveau(151L)).hasValueSatisfying(resume -> {
      assertThat(resume.code()).isEqualTo("ING3");
      assertThat(resume.libelle()).isEqualTo("Ing 3");
      assertThat(resume.libelleCycle()).isEqualTo("Ingénieur");
    });
  }
}
