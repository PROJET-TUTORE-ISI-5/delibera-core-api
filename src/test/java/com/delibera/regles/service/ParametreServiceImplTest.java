package com.delibera.regles.service;

import static com.delibera.regles.fixtures.ReferentielFictif.avecId;
import static com.delibera.regles.fixtures.ReferentielFictif.reglages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.fixtures.ReferentielFictif;
import com.delibera.regles.repository.ParametreDeliberationRepository;
import com.delibera.regles.service.VuesRegles.DonneesParametres;
import com.delibera.regles.service.VuesRegles.DonneesReglages;
import com.delibera.regles.service.VuesRegles.JeuParametresVue;
import com.delibera.regles.service.VuesRegles.Reference;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** Gestion des jeux de paramètres (CU13 ; SPEC, section 13). */
class ParametreServiceImplTest {

  private static final LocalDateTime AVANT = LocalDateTime.of(2025, 9, 1, 8, 0);

  private final ReferentielFictif ref = new ReferentielFictif();
  private ParametreDeliberationRepository jeux;
  private ResolutionService resolution;
  private JournalRegles journal;
  private ParametreServiceImpl service;

  @BeforeEach
  void preparer() {
    jeux = mock(ParametreDeliberationRepository.class);
    resolution = mock(ResolutionService.class);
    journal = mock(JournalRegles.class);
    ReferentielService referentiel = mock(ReferentielService.class);
    when(referentiel.anneeParId(2L)).thenReturn(ref.annee);
    when(referentiel.cycleParId(1L)).thenReturn(ref.ing);
    when(referentiel.niveaux()).thenReturn(List.of(ref.ing1, ref.ing2, ref.ing3, ref.ing4,
        ref.ing5, ref.l1));
    when(jeux.save(any(ParametreDeliberation.class)))
        .thenAnswer(i -> avecId(i.getArgument(0), 900L));
    service = new ParametreServiceImpl(jeux, referentiel, resolution, journal,
        Clock.fixed(Instant.parse("2026-09-20T08:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void laListeDonneLesNiveauxQueChaqueJeuActifCouvre() {
    // Étant donné les jeux actifs de l'école, du cycle Ingénieur et d'Ing 5
    ParametreDeliberation ecole = actif(1L, PorteeParametres.ECOLE, null, null);
    ParametreDeliberation cycle = actif(2L, PorteeParametres.CYCLE, ref.ing, null);
    ParametreDeliberation ing5 = actif(3L, PorteeParametres.NIVEAU, null, ref.ing5);
    ParametreDeliberation brouillon = avecId(jeu(PorteeParametres.NIVEAU, null, ref.ing4), 4L);
    when(jeux.findByStatut(StatutVersion.ACTIVE)).thenReturn(List.of(ecole, cycle, ing5));
    when(jeux.findById(1L)).thenReturn(Optional.of(ecole));
    when(jeux.findById(2L)).thenReturn(Optional.of(cycle));
    when(jeux.findById(4L)).thenReturn(Optional.of(brouillon));

    // Alors le cycle couvre Ing 1 à Ing 4, l'école L1 seulement, un brouillon rien
    assertThat(service.lire(2L).niveauxAppliques()).extracting(Reference::code)
        .containsExactly("ING1", "ING2", "ING3", "ING4");
    assertThat(service.lire(1L).niveauxAppliques()).extracting(Reference::code)
        .containsExactly("L1");
    JeuParametresVue vueBrouillon = service.lire(4L);
    assertThat(vueBrouillon.niveauxAppliques()).isEmpty();
    assertThat(vueBrouillon.portee()).isEqualTo(PorteeParametres.NIVEAU);
    assertThat(vueBrouillon.modifiable()).isTrue();
  }

  @Test
  void unSecondJeuDeMemePorteeEtDeMemeAnneeEstRefuse() {
    when(jeux.findByAnneeId(2L)).thenReturn(List.of(actif(1L, PorteeParametres.CYCLE, ref.ing,
        null)));

    assertThatThrownBy(() -> service.creer(donnees(PorteeParametres.CYCLE, 1L, "10", "7")))
        .extracting("code").isEqualTo(ParametreServiceImpl.PORTEE_DEJA_COUVERTE);
    verify(jeux, never()).save(any());
  }

  @Test
  void creerEnregistreUnBrouillonEtLeJournalise() {
    when(jeux.findByAnneeId(2L)).thenReturn(List.of(actif(1L, PorteeParametres.ECOLE, null,
        null)));

    JeuParametresVue vue = service.creer(donnees(PorteeParametres.CYCLE, 1L, "10", "7"));

    assertThat(vue.statut()).isEqualTo(StatutVersion.BROUILLON);
    assertThat(vue.cycle().code()).isEqualTo("ING");
    assertThat(vue.annee().code()).isEqualTo("2026-2027");
    verify(journal).parametres(eq(JournalRegles.PARAMETRES_CREES), eq(900L), any(), eq(vue));
  }

  @Test
  void uneNoteEliminatoireTropHauteEstRefusee() {
    assertThatThrownBy(() -> service.creer(donnees(PorteeParametres.ECOLE, null, "10", "10")))
        .extracting("code").isEqualTo("NOTE_ELIMINATOIRE_INVALIDE");
  }

  @Test
  void unJeuFigeParUneDeliberationEnSeanceNeSeModifiePlusSurPlace() {
    ParametreDeliberation actif = actif(1L, PorteeParametres.ECOLE, null, null);
    when(jeux.findById(1L)).thenReturn(Optional.of(actif));
    when(jeux.findByStatut(StatutVersion.ACTIVE)).thenReturn(List.of(actif));
    when(jeux.deliberationsFigees(1L)).thenReturn(1); // décision 0041

    assertThat(service.lire(1L).modifiable()).isFalse();
    assertThat(service.lire(1L).deliberations()).isEqualTo(1);
    assertThatThrownBy(() -> service.modifier(1L, donnees(PorteeParametres.ECOLE, null, "12",
        "6"))).extracting("code").isEqualTo(ParametreDeliberation.PARAMETRES_NON_MODIFIABLES);
  }

  @Test
  void unJeuActifNonFigeSeModifieSurPlace() {
    ParametreDeliberation actif = actif(1L, PorteeParametres.ECOLE, null, null);
    when(jeux.findById(1L)).thenReturn(Optional.of(actif));
    when(jeux.findByStatut(StatutVersion.ACTIVE)).thenReturn(List.of(actif));

    JeuParametresVue vue = service.modifier(1L, donnees(PorteeParametres.ECOLE, null, "12",
        "5"));

    assertThat(vue.statut()).isEqualTo(StatutVersion.ACTIVE);
    assertThat(vue.noteValidation()).isEqualByComparingTo("12");
    verify(journal).parametres(eq(JournalRegles.PARAMETRES_MODIFIES), eq(1L), any(), eq(vue));
  }

  @Test
  void activerArchiveLeJeuActifDeMemePorteeAvantDActiver() {
    ParametreDeliberation v1 = actif(1L, PorteeParametres.CYCLE, ref.ing, null);
    ParametreDeliberation v2 = avecId(v1.nouvelleVersion(2, reglages("10", "6")), 2L);
    ParametreDeliberation ecole = actif(3L, PorteeParametres.ECOLE, null, null);
    when(jeux.findById(2L)).thenReturn(Optional.of(v2));
    when(jeux.findByAnneeId(2L)).thenReturn(List.of(v1, v2, ecole));

    JeuParametresVue vue = service.activer(2L);

    assertThat(v1.getStatut()).isEqualTo(StatutVersion.ARCHIVEE);
    assertThat(ecole.getStatut()).isEqualTo(StatutVersion.ACTIVE);
    assertThat(vue.statut()).isEqualTo(StatutVersion.ACTIVE);
    InOrder ordre = inOrder(journal, jeux);
    ordre.verify(journal).parametres(eq(JournalRegles.PARAMETRES_ARCHIVES), eq(1L), any(),
        any());
    ordre.verify(jeux).flush();
    ordre.verify(journal).parametres(eq(JournalRegles.PARAMETRES_ACTIVES), eq(2L), any(), any());
  }

  @Test
  void laNouvelleVersionSuitLaPlusRecenteEtRefuseUnSecondBrouillon() {
    ParametreDeliberation v1 = actif(1L, PorteeParametres.CYCLE, ref.ing, null);
    when(jeux.findById(1L)).thenReturn(Optional.of(v1));
    when(jeux.findByAnneeId(2L)).thenReturn(List.of(v1));
    DonneesReglages reglages = new DonneesReglages(60, BigDecimal.TEN, new BigDecimal("6"), true,
        ModeRattrapage.REMPLACE_SN, ModeMoyenne.ARITHMETIQUE, CombinaisonCC.MEILLEURE_NOTE,
        TraitementAbsence.NON_EVALUE, 5, 2, true, true);

    JeuParametresVue vue = service.nouvelleVersion(1L, reglages);

    assertThat(vue.version()).isEqualTo(2);
    assertThat(vue.modeMoyenne()).isEqualTo(ModeMoyenne.ARITHMETIQUE);
    assertThat(vue.presumerCreditsAnterieurs()).isTrue();
    assertThat(vue.presumerTroncCommun()).isTrue();
    assertThat(v1.getModeMoyenne()).isEqualTo(ModeMoyenne.PONDEREE_PAR_CREDITS);

    ParametreDeliberation brouillon = avecId(v1.nouvelleVersion(2, reglages("10", "6")), 2L);
    when(jeux.findByAnneeId(2L)).thenReturn(List.of(v1, brouillon));
    assertThatThrownBy(() -> service.nouvelleVersion(1L, reglages))
        .extracting("code").isEqualTo(ParametreServiceImpl.BROUILLON_EXISTANT);
  }

  @Test
  void leJeuApplicableVientDeLaResolution() {
    ParametreDeliberation cycle = actif(2L, PorteeParametres.CYCLE, ref.ing, null);
    when(resolution.parametresApplicables(2L, 13L)).thenReturn(cycle);
    when(jeux.findByStatut(StatutVersion.ACTIVE)).thenReturn(List.of(cycle));

    assertThat(service.applicable(2L, 13L).id()).isEqualTo(2L);
  }

  @Test
  void unJeuInconnuEstIntrouvable() {
    when(jeux.findById(9L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.lire(9L))
        .extracting("code").isEqualTo("RESSOURCE_INTROUVABLE");
  }

  private ParametreDeliberation jeu(PorteeParametres portee,
      Cycle cycle, Niveau niveau) {
    return new ParametreDeliberation(ref.annee, portee, cycle, niveau, reglages("10", "7"));
  }

  private ParametreDeliberation actif(Long id, PorteeParametres portee,
      Cycle cycle, Niveau niveau) {
    ParametreDeliberation jeu = avecId(jeu(portee, cycle, niveau), id);
    jeu.activer(AVANT);
    return jeu;
  }

  private static DonneesParametres donnees(PorteeParametres portee, Long cycleId,
      String noteValidation, String noteEliminatoire) {
    return new DonneesParametres(2L, portee, cycleId, null, 60, new BigDecimal(noteValidation),
        new BigDecimal(noteEliminatoire), true, ModeRattrapage.REMPLACE_SN,
        ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE, TraitementAbsence.ZERO, 7, 3, null, null);
  }
}
