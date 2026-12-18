package com.delibera.importation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.AcquisECRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.repository.InscriptionPedagogiqueRepository;
import com.delibera.importation.repository.NoteRepository;
import com.delibera.referentiel.domaine.EC;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Lecture groupée pour M6 et M7, enregistrement des acquis de la clôture. */
class InscriptionServiceImplTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private final Etudiant alice = avecId(new Etudiant("ETU-0001", "Test", "Fictif", null), 201L);
  private InscriptionPedagogiqueRepository pedagogiques;
  private NoteRepository notes;
  private AcquisECRepository acquis;
  private InscriptionServiceImpl service;

  @BeforeEach
  void preparer() {
    pedagogiques = mock(InscriptionPedagogiqueRepository.class);
    notes = mock(NoteRepository.class);
    acquis = mock(AcquisECRepository.class);
    when(acquis.couples(anyCollection())).thenReturn(List.of());
    service = new InscriptionServiceImpl(mock(InscriptionAnnuelleRepository.class),
        pedagogiques, notes, acquis);
  }

  @Test
  void uneListeVideNeLitRien() {
    assertThat(service.pedagogiques(List.of())).isEmpty();
    assertThat(service.notesActives(List.of())).isEmpty();
    assertThat(service.acquis(List.of())).isEmpty();
    service.enregistrerAcquis(List.of());
    verifyNoInteractions(pedagogiques, notes, acquis);
  }

  @Test
  void lesAcquisDeLaClotureSontEnregistres() {
    List<AcquisEC> nouveaux = List.of(acquis(ref.ecAlgo), acquis(ref.ecProg));

    service.enregistrerAcquis(nouveaux);

    verify(acquis).saveAll(nouveaux);
  }

  @Test
  void unEcDejaCrediteEstRefuse() {
    when(acquis.couples(anyCollection())).thenReturn(List.of("201|71"));

    assertThatThrownBy(() -> service.enregistrerAcquis(List.of(acquis(ref.ecAlgo))))
        .isInstanceOf(ConflitException.class)
        .extracting("code").isEqualTo(InscriptionServiceImpl.ACQUIS_EXISTANT);
    assertThatThrownBy(() -> service.enregistrerAcquis(List.of(acquis(ref.ecProg),
        acquis(ref.ecProg)))).isInstanceOf(ConflitException.class);
    verify(acquis, never()).saveAll(any());
  }

  private AcquisEC acquis(EC ec) {
    return new AcquisEC(alice, ec, ref.annee, 4, OrigineAcquis.DELIBERATION,
        LocalDate.of(2027, 7, 15), null);
  }
}
