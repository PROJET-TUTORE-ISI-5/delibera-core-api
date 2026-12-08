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
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.repository.CycleRepository;
import com.delibera.referentiel.repository.NiveauRepository;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class NiveauServiceImplTest {

  private NiveauRepository niveaux;
  private CycleRepository cycles;
  private NiveauServiceImpl service;

  @BeforeEach
  void preparer() {
    niveaux = mock(NiveauRepository.class);
    cycles = mock(CycleRepository.class);
    service = new NiveauServiceImpl(niveaux, cycles, mock(JournalReferentiel.class));
  }

  @Test
  void listerSansCyclePasseParFindAll() {
    when(niveaux.findAll(Pageable.unpaged())).thenReturn(org.springframework.data.domain.Page.empty());

    service.lister(null, Pageable.unpaged());

    verify(niveaux).findAll(Pageable.unpaged());
    verify(niveaux, never()).findByCycleId(any(), any());
  }

  @Test
  void listerAvecCycleFiltreParCycle() {
    when(niveaux.findByCycleId(51L, Pageable.unpaged()))
        .thenReturn(org.springframework.data.domain.Page.empty());

    service.lister(51L, Pageable.unpaged());

    verify(niveaux).findByCycleId(51L, Pageable.unpaged());
  }

  @Test
  void creerRefuseUnCodeDejaUtilise() {
    when(niveaux.existsByCode("ING3")).thenReturn(true);

    assertThatThrownBy(() -> service.creer(donnees("ING3", 51L, null)))
        .isInstanceOf(ConflitException.class)
        .hasFieldOrPropertyWithValue("code", NiveauServiceImpl.CODE_NIVEAU_DEJA_UTILISE);
    verify(niveaux, never()).save(any());
  }

  @Test
  void creerRefuseUnCycleInconnu() {
    when(niveaux.existsByCode("ING3")).thenReturn(false);
    when(cycles.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.creer(donnees("ING3", 99L, null)))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  @Test
  void creerRefuseUnNiveauDejaPrecede() throws Exception {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    Niveau suivant = new Niveau("ING4", 4, "Ing 4", false, cycle);
    Niveau precedent = new Niveau("ING2", 2, "Ing 2", false, cycle);
    fixerId(suivant, 40L);
    fixerId(precedent, 20L);
    when(niveaux.existsByCode("ING3")).thenReturn(false);
    when(cycles.findById(51L)).thenReturn(Optional.of(cycle));
    when(niveaux.findById(40L)).thenReturn(Optional.of(suivant));
    when(niveaux.findByNiveauSuivantId(40L)).thenReturn(Optional.of(precedent));

    assertThatThrownBy(() -> service.creer(donnees("ING3", 51L, 40L)))
        .isInstanceOf(ConflitException.class)
        .hasFieldOrPropertyWithValue("code", NiveauServiceImpl.NIVEAU_DEJA_PRECEDE);
  }

  @Test
  void creerEnregistreUnNiveauSansSuivant() {
    Cycle cycle = new Cycle("ING", "Ingénieur");
    when(niveaux.existsByCode("ING5")).thenReturn(false);
    when(cycles.findById(51L)).thenReturn(Optional.of(cycle));
    when(niveaux.save(any(Niveau.class))).thenAnswer(invocation -> invocation.getArgument(0));

    Niveau cree = service.creer(donnees("ING5", 51L, null));

    assertThat(cree.getCode()).isEqualTo("ING5");
    assertThat(cree.isDiplomant()).isTrue();
    assertThat(cree.getNiveauSuivant()).isNull();
  }

  @Test
  void modifierRefuseUnNiveauInconnu() {
    when(niveaux.findById(99L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.modifier(99L, donnees("ING3", 51L, null)))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  private static DonneesNiveau donnees(String code, Long cycleId, Long niveauSuivantId) {
    boolean diplomant = "ING5".equals(code);
    int numero = Character.getNumericValue(code.charAt(code.length() - 1));
    return new DonneesNiveau(code, numero, "Niveau " + code, diplomant, cycleId, niveauSuivantId);
  }

  private static void fixerId(com.delibera.commun.entite.EntiteBase entite, Long id)
      throws Exception {
    var champ = com.delibera.commun.entite.EntiteBase.class.getDeclaredField("id");
    champ.setAccessible(true);
    champ.set(entite, id);
  }
}
