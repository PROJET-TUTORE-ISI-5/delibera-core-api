package com.delibera.referentiel.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.repository.CycleRepository;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class CycleServiceImplTest {

  private CycleRepository cycles;
  private CycleServiceImpl service;

  @BeforeEach
  void preparer() {
    cycles = mock(CycleRepository.class);
    service = new CycleServiceImpl(cycles, mock(JournalReferentiel.class));
  }

  @Test
  void listerRenvoieLaPageDuDepot() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    when(cycles.findAll(Pageable.unpaged())).thenReturn(new PageImpl<>(List.of(cycle)));

    Page<Cycle> page = service.lister(Pageable.unpaged());

    assertThat(page.getContent()).containsExactly(cycle);
  }

  @Test
  void lireUnCycleInconnuLeveUneErreur() {
    when(cycles.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.lire(99L))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  @Test
  void creerRefuseUnCodeDejaUtilise() {
    when(cycles.existsByCode("ING")).thenReturn(true);

    assertThatThrownBy(() -> service.creer("ING", "Ingénieur"))
        .isInstanceOf(ConflitException.class)
        .hasFieldOrPropertyWithValue("code", CycleServiceImpl.CODE_CYCLE_DEJA_UTILISE);
    verify(cycles, never()).save(any());
  }

  @Test
  void creerEnregistreUnNouveauCycle() {
    when(cycles.existsByCode("ING")).thenReturn(false);
    when(cycles.save(any(Cycle.class))).thenAnswer(invocation -> invocation.getArgument(0));

    Cycle cree = service.creer("ING", "Ingénieur");

    assertThat(cree.getCode()).isEqualTo("ING");
    assertThat(cree.getLibelle()).isEqualTo("Ingénieur");
  }

  @Test
  void modifierRefuseUnCodeDejaUtiliseParUnAutre() {
    Cycle existant = new Cycle("ING", "Ingénieur");
    when(cycles.findById(1L)).thenReturn(Optional.of(existant));
    when(cycles.existsByCodeAndIdNot("LIC", 1L)).thenReturn(true);

    assertThatThrownBy(() -> service.modifier(1L, "LIC", "Licence"))
        .isInstanceOf(ConflitException.class)
        .hasFieldOrPropertyWithValue("code", CycleServiceImpl.CODE_CYCLE_DEJA_UTILISE);
  }

  @Test
  void modifierRemplaceCodeEtLibelle() {
    Cycle existant = new Cycle("ING", "Ingénieur");
    when(cycles.findById(1L)).thenReturn(Optional.of(existant));
    when(cycles.existsByCodeAndIdNot("ING", 1L)).thenReturn(false);

    Cycle modifie = service.modifier(1L, "ING", "Cycle ingénieur");

    assertThat(modifie.getLibelle()).isEqualTo("Cycle ingénieur");
  }
}
