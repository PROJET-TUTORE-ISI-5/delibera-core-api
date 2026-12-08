package com.delibera.regles.service;

import static com.delibera.regles.domaine.OperateurComparaison.SUP_EGAL;
import static com.delibera.regles.fixtures.ReferentielFictif.avecId;
import static com.delibera.regles.fixtures.ReferentielFictif.credits;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.domaine.VariableRegle;
import com.delibera.regles.fixtures.ReferentielFictif;
import com.delibera.regles.repository.ReglePassageRepository;
import com.delibera.regles.service.VuesRegles.DonneesCondition;
import com.delibera.regles.service.VuesRegles.DonneesRegle;
import com.delibera.regles.service.VuesRegles.DonneesVersionRegle;
import com.delibera.regles.service.VuesRegles.ReglePassageVue;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** Gestion des règles de passage (CU02 ; SPEC, section 13). */
class RegleServiceImplTest {

  private static final LocalDate EFFET = LocalDate.of(2026, 10, 1);
  private static final Instant MAINTENANT = Instant.parse("2026-09-20T08:00:00Z");

  private final ReferentielFictif ref = new ReferentielFictif();
  private ReglePassageRepository regles;
  private ControleAccesService acces;
  private JournalRegles journal;
  private RegleServiceImpl service;

  @BeforeEach
  void preparer() {
    regles = mock(ReglePassageRepository.class);
    acces = mock(ControleAccesService.class);
    journal = mock(JournalRegles.class);
    ReferentielService referentiel = mock(ReferentielService.class);
    when(referentiel.niveauParId(11L)).thenReturn(ref.ing1);
    when(referentiel.niveauParId(13L)).thenReturn(ref.ing3);
    when(referentiel.filiereParId(42L)).thenReturn(ref.isi);
    when(referentiel.specialiteParId(51L)).thenReturn(ref.gl);
    when(regles.save(any(ReglePassage.class))).thenAnswer(i -> avecId(i.getArgument(0), 900L));
    service = new RegleServiceImpl(regles, referentiel, acces, journal,
        Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  @Test
  void creerEnregistreUnBrouillonEnMajusculesEtLeJournalise() {
    // Quand on crée une règle d'Ing 1 avec deux conditions dans le désordre
    ReglePassageVue vue = service.creer(donnees("ing-n1-n2", 11L, List.of(
        condition(2, VariableRegle.DETTE_NIVEAU, OperateurComparaison.EGAL, "0", false, null,
            11L),
        condition(1, VariableRegle.CREDITS_ANNUELS, SUP_EGAL, "45", true, "42", null))));

    // Alors c'est un brouillon v1, code en majuscules, conditions renumérotées dans l'ordre
    assertThat(vue.code()).isEqualTo("ING-N1-N2");
    assertThat(vue.version()).isEqualTo(1);
    assertThat(vue.statut()).isEqualTo(StatutVersion.BROUILLON);
    assertThat(vue.modifiable()).isTrue();
    assertThat(vue.niveauArrivee().code()).isEqualTo("ING2");
    assertThat(vue.conditions()).extracting(c -> c.variable())
        .containsExactly(VariableRegle.CREDITS_ANNUELS, VariableRegle.DETTE_NIVEAU);
    assertThat(vue.conditions().get(1).niveau().id()).isEqualTo(11L);
    verify(acces).verifier("REGLE_GERER", Cible.niveau(null, 1L, 11L));
    verify(journal).regle(eq(JournalRegles.REGLE_CREEE), eq(900L), isNull(), eq(vue));
  }

  @Test
  void unCodeDejaUtiliseEstRefuse() {
    when(regles.existsByCode("ING-N1-N2")).thenReturn(true);

    assertThatThrownBy(() -> service.creer(donnees("ING-N1-N2", 11L, List.of(credits45()))))
        .extracting("code").isEqualTo(RegleServiceImpl.CODE_REGLE_DEJA_UTILISE);
    verify(regles, never()).save(any());
  }

  @Test
  void horsDeSonPerimetreLeGestionnaireEstRefuse() {
    doThrow(new AccesRefuseException("Refusé")).when(acces)
        .verifier("REGLE_GERER", Cible.niveau(null, 1L, 13L));

    assertThatThrownBy(() -> service.creer(donnees("ING-N3-N4", 13L, List.of(credits45()))))
        .isInstanceOf(AccesRefuseException.class);
    verify(regles, never()).save(any());
  }

  @Test
  void activerArchiveDAbordLaRegleActiveDeMemePortee() {
    // Étant donné une règle active et le brouillon de sa version 2
    ReglePassage v1 = regle(1L);
    v1.activer(LocalDateTime.of(2025, 9, 1, 8, 0));
    ReglePassage v2 = avecId(v1.nouvelleVersion(2), 2L);
    ReglePassage autreFiliere = avecId(new ReglePassage("ING-N1-TC", "TC", ref.ing1,
        ref.troncCommun, null, EFFET, OperateurLogique.ET, List.of(credits45Entite())), 3L);
    autreFiliere.activer(LocalDateTime.of(2025, 9, 1, 8, 0));
    when(regles.findById(2L)).thenReturn(Optional.of(v2));
    when(regles.findByNiveauIdAndStatut(11L, StatutVersion.ACTIVE))
        .thenReturn(List.of(v1, autreFiliere));

    // Quand on l'active
    ReglePassageVue vue = service.activer(2L);

    // Alors la v1 est archivée et enregistrée avant l'activation ; l'autre portée ne change pas
    assertThat(v1.getStatut()).isEqualTo(StatutVersion.ARCHIVEE);
    assertThat(autreFiliere.getStatut()).isEqualTo(StatutVersion.ACTIVE);
    assertThat(vue.statut()).isEqualTo(StatutVersion.ACTIVE);
    assertThat(vue.dateActivation()).isEqualTo(LocalDateTime.of(2026, 9, 20, 8, 0));
    InOrder ordre = inOrder(journal, regles);
    ordre.verify(journal).regle(eq(JournalRegles.REGLE_ARCHIVEE), eq(1L), any(), any());
    ordre.verify(regles).flush();
    ordre.verify(journal).regle(eq(JournalRegles.REGLE_ACTIVEE), eq(2L), any(), any());
  }

  @Test
  void uneRegleActiveNeSActivePasDeuxFois() {
    ReglePassage active = regle(1L);
    active.activer(LocalDateTime.of(2025, 9, 1, 8, 0));
    when(regles.findById(1L)).thenReturn(Optional.of(active));

    assertThatThrownBy(() -> service.activer(1L))
        .extracting("code").isEqualTo(ReglePassage.REGLE_NON_ACTIVABLE);
    verify(regles, never()).flush();
  }

  @Test
  void laNouvelleVersionSuitLaPlusRecenteEtRefuseUnSecondBrouillon() {
    // Étant donné une règle dont la version la plus récente est la 3
    ReglePassage source = regle(1L);
    source.activer(LocalDateTime.of(2025, 9, 1, 8, 0));
    when(regles.findById(1L)).thenReturn(Optional.of(source));
    when(regles.versionMax("ING-N1-N2")).thenReturn(3);
    DonneesVersionRegle donnees = new DonneesVersionRegle("Passage révisé", EFFET.plusYears(1),
        OperateurLogique.ET, List.of(condition(1, VariableRegle.CREDITS_ANNUELS, SUP_EGAL, "48",
            true, "44", null)));

    // Quand on crée une nouvelle version
    ReglePassageVue vue = service.nouvelleVersion(1L, donnees);

    // Alors c'est la version 4, en brouillon, avec le nouveau contenu ; la source ne change pas
    assertThat(vue.version()).isEqualTo(4);
    assertThat(vue.statut()).isEqualTo(StatutVersion.BROUILLON);
    assertThat(vue.conditions().getFirst().valeur()).isEqualByComparingTo("48");
    assertThat(source.getConditions().getFirst().getValeur()).isEqualByComparingTo("45");
    verify(journal).regle(eq(JournalRegles.REGLE_NOUVELLE_VERSION), eq(900L), any(), eq(vue));

    // Et un second brouillon est refusé
    when(regles.existsByCodeAndStatut("ING-N1-N2", StatutVersion.BROUILLON)).thenReturn(true);
    assertThatThrownBy(() -> service.nouvelleVersion(1L, donnees))
        .extracting("code").isEqualTo(RegleServiceImpl.BROUILLON_EXISTANT);
  }

  @Test
  void modifierUnBrouillonDeVersion1PeutChangerSaPortee() {
    // Étant donné un brouillon v1 d'Ing 1
    ReglePassage brouillon = regle(1L);
    when(regles.findById(1L)).thenReturn(Optional.of(brouillon));

    // Quand on le déplace en Ing 3, ISI, spécialité GL
    ReglePassageVue vue = service.modifier(1L, new DonneesRegle("ing-n3-gl", "Ing 3 GL", 13L,
        42L, 51L, EFFET, OperateurLogique.OU, List.of(credits45())));

    // Alors code et portée suivent ; la modification est journalisée
    assertThat(vue.code()).isEqualTo("ING-N3-GL");
    assertThat(vue.specialite().code()).isEqualTo("GL");
    assertThat(vue.combinaison()).isEqualTo(OperateurLogique.OU);
    verify(journal).regle(eq(JournalRegles.REGLE_MODIFIEE), eq(1L), any(), eq(vue));
  }

  @Test
  void modifierUneRegleActiveEstRefuse() {
    ReglePassage active = regle(1L);
    active.activer(LocalDateTime.of(2025, 9, 1, 8, 0));
    when(regles.findById(1L)).thenReturn(Optional.of(active));

    assertThatThrownBy(() -> service.modifier(1L,
        donnees("ING-N1-N2", 11L, List.of(credits45()))))
        .extracting("code").isEqualTo(ReglePassage.REGLE_NON_MODIFIABLE);
  }

  @Test
  void lesVersionsDUnCodeInconnuSontIntrouvables() {
    when(regles.findByCodeOrderByVersionDesc("X")).thenReturn(List.of());
    assertThatThrownBy(() -> service.versions("x"))
        .extracting("code").isEqualTo("RESSOURCE_INTROUVABLE");

    when(regles.findByCodeOrderByVersionDesc("ING-N1-N2")).thenReturn(List.of(regle(1L)));
    assertThat(service.versions("ing-n1-n2")).singleElement()
        .extracting(ReglePassageVue::deliberations).isEqualTo(0);
  }

  private ReglePassage regle(Long id) {
    return avecId(new ReglePassage("ING-N1-N2", "Passage d'Ing 1 en Ing 2", ref.ing1, null,
        null, EFFET, OperateurLogique.ET, List.of(credits45Entite())), id);
  }

  private static com.delibera.regles.domaine.ConditionRegle credits45Entite() {
    return credits(1, SUP_EGAL, 45, true, 42);
  }

  private static DonneesCondition credits45() {
    return condition(1, VariableRegle.CREDITS_ANNUELS, SUP_EGAL, "45", true, "42", null);
  }

  private static DonneesCondition condition(int ordre, VariableRegle variable,
      OperateurComparaison op, String valeur, boolean derogeable, String seuil, Long niveauId) {
    return new DonneesCondition(ordre, variable, op, new BigDecimal(valeur), derogeable,
        seuil == null ? null : new BigDecimal(seuil), niveauId, null);
  }

  private static DonneesRegle donnees(String code, Long niveauId,
      List<DonneesCondition> conditions) {
    return new DonneesRegle(code, "Passage", niveauId, null, null, EFFET, OperateurLogique.ET,
        conditions);
  }
}
