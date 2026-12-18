package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.importation.repository.EtudiantRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

/** Consultation des étudiants et des inscriptions : isolation et périmètre (A8). */
class EtudiantServiceImplTest {

  private static final Long ECOLE = 3L;

  private final ReferentielFictif ref = new ReferentielFictif();
  private EtudiantRepository etudiants;
  private InscriptionAnnuelleRepository inscriptions;
  private ReferentielService referentiel;
  private ControleAccesService acces;
  private EtudiantServiceImpl service;

  @BeforeEach
  void preparer() {
    etudiants = mock(EtudiantRepository.class);
    inscriptions = mock(InscriptionAnnuelleRepository.class);
    referentiel = mock(ReferentielService.class);
    acces = mock(ControleAccesService.class);
    ReflectionTestUtils.setField(ref.annee, "ecoleId", ECOLE);
    ReflectionTestUtils.setField(ref.ing3, "ecoleId", ECOLE);
    when(referentiel.anneeParId(51L)).thenReturn(ref.annee);
    when(referentiel.niveauParId(13L)).thenReturn(ref.ing3);
    ContexteEcole.definir(ECOLE);
    service = new EtudiantServiceImpl(etudiants, inscriptions, referentiel, acces);
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void laRechercheIgnoreUnTexteVide() {
    when(etudiants.rechercher(eq(null), any())).thenReturn(Page.empty());

    assertThat(service.rechercher("  ", Pageable.unpaged())).isEmpty();
    verify(etudiants).rechercher(null, Pageable.unpaged());
  }

  @Test
  void unEtudiantDUneAutreEcoleEstIntrouvable() {
    Etudiant autre = new Etudiant("ETU-0001", "Exemple", "Alice", null);
    ReflectionTestUtils.setField(autre, "ecoleId", 4L);
    when(etudiants.findById(301L)).thenReturn(Optional.of(autre));

    assertThatThrownBy(() -> service.lire(301L))
        .isInstanceOf(RessourceIntrouvableException.class);
    verifyNoInteractions(inscriptions);
  }

  @Test
  void laPopulationDUnNiveauHorsDuPerimetreEstRefusee() {
    Cible ing3 = Cible.niveau(null, ref.cycle.getId(), ref.ing3.getId());
    doThrow(new AccesRefuseException("Hors périmètre")).when(acces)
        .verifier("DOSSIER_CONSULTER", ing3);

    assertThatThrownBy(() -> service.inscriptions(51L, 13L, Pageable.unpaged()))
        .isInstanceOf(AccesRefuseException.class);
    verifyNoInteractions(inscriptions);
  }

  @Test
  void uneAnneeOuUnNiveauDUneAutreEcoleSontIntrouvables() {
    ReflectionTestUtils.setField(ref.ing3, "ecoleId", 4L);

    assertThatThrownBy(() -> service.inscriptions(51L, 13L, Pageable.unpaged()))
        .isInstanceOf(RessourceIntrouvableException.class);
    verifyNoInteractions(acces, inscriptions);
  }
}
