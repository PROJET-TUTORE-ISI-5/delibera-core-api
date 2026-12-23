package com.delibera.ecole.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.repository.EcoleRepository;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EcoleServiceImplTest {

  private EcoleRepository ecoles;
  private EcoleServiceImpl service;

  @BeforeEach
  void preparer() {
    ecoles = mock(EcoleRepository.class);
    service = new EcoleServiceImpl(ecoles, mock(LogosEcole.class));
  }

  private static Ecole ecole(boolean doubleAuthentification) {
    return new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala",
        doubleAuthentification, LocalDate.of(2026, 9, 1));
  }

  @Test
  void uneEcoleActiveEstActive() {
    when(ecoles.findById(1L)).thenReturn(Optional.of(ecole(false)));

    assertThat(service.estActive(1L)).isTrue();
  }

  @Test
  void uneEcoleSuspendueNEstPasActive() {
    Ecole ecole = ecole(false);
    ecole.suspendre("Fin du contrat");
    when(ecoles.findById(1L)).thenReturn(Optional.of(ecole));

    assertThat(service.estActive(1L)).isFalse();
  }

  @Test
  void uneEcoleInconnueOuAbsenteNEstPasActive() {
    when(ecoles.findById(99L)).thenReturn(Optional.empty());

    assertThat(service.estActive(99L)).isFalse();
    assertThat(service.estActive(null)).isFalse();
  }

  @Test
  void laDoubleAuthentificationSuitLeReglageDeLEcole() {
    when(ecoles.findById(1L)).thenReturn(Optional.of(ecole(true)));
    when(ecoles.findById(2L)).thenReturn(Optional.of(ecole(false)));

    assertThat(service.exigeDoubleAuthentification(1L)).isTrue();
    assertThat(service.exigeDoubleAuthentification(2L)).isFalse();
  }

  @Test
  void laDoubleAuthentificationDUneEcoleInconnueEstIntrouvable() {
    when(ecoles.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.exigeDoubleAuthentification(99L))
        .isInstanceOf(RessourceIntrouvableException.class);
    assertThatThrownBy(() -> service.exigeDoubleAuthentification(null))
        .isInstanceOf(RessourceIntrouvableException.class);
  }
}
