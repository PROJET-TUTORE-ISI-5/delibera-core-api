package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** Noms des auteurs du journal (M9, CU11). */
class AnnuaireUtilisateursImplTest {

  private final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
  private final AnnuaireUtilisateursImpl annuaire = new AnnuaireUtilisateursImpl(utilisateurs);

  @Test
  void donneLePrenomEtLeNomDeChaqueCompteConnu() {
    // Étant donné un compte connu
    Utilisateur paul = new Utilisateur("paul@sji.test", "Paul", "NGONO", 5L);
    ReflectionTestUtils.setField(paul, "id", 1L);
    when(utilisateurs.findAllById(List.of(1L, 2L))).thenReturn(List.of(paul));

    // Quand on demande deux identifiants, dont un en double et un nul
    var noms = annuaire.nomsComplets(Arrays.asList(1L, 2L, 1L, null));

    // Alors seul le compte connu a un nom
    assertThat(noms).containsOnlyKeys(1L).containsEntry(1L, "Paul NGONO");
  }

  @Test
  void sansIdentifiantAucuneLecture() {
    assertThat(annuaire.nomsComplets(List.of())).isEmpty();
    verify(utilisateurs, never()).findAllById(any());
  }
}
