package com.delibera.audit.service;

import static com.delibera.audit.fixtures.EntreesFictives.avecId;
import static com.delibera.audit.fixtures.EntreesFictives.classeCreee;
import static com.delibera.audit.fixtures.EntreesFictives.decision;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.CriteresJournal;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.audit.service.VuesAudit.DetailEntreeAudit;
import com.delibera.audit.service.VuesAudit.EntreeAudit;
import com.delibera.audit.service.VuesAudit.FichierExport;
import com.delibera.audit.service.VuesAudit.FiltreAudit;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.service.AnnuaireUtilisateurs;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import tools.jackson.databind.json.JsonMapper;

/** Consultation du journal (CU11 ; SPEC, sections 4, 7 et 9). */
class ConsultationJournalImplTest {

  private static final Long SJI = 5L;
  private static final Long PAUL = 1201L;
  private static final LocalDateTime JUILLET = LocalDateTime.of(2026, 7, 10, 9, 30);

  private JournalAuditRepository journal;
  private AuditService audit;
  private EcoleService ecoles;
  private ConsultationJournalImpl service;

  @BeforeEach
  void preparer() {
    journal = mock(JournalAuditRepository.class);
    audit = mock(AuditService.class);
    ecoles = mock(EcoleService.class);
    AnnuaireUtilisateurs annuaire = mock(AnnuaireUtilisateurs.class);
    when(annuaire.nomsComplets(anyCollection())).thenReturn(Map.of(PAUL, "Paul NGONO"));
    when(ecoles.infos(SJI)).thenReturn(Optional.of(new InfosEcole(SJI, "Saint-Jean Ingénieur",
        "SJI", "Africa/Douala", true, false)));
    service = new ConsultationJournalImpl(journal, annuaire, ecoles, audit,
        JsonMapper.builder().build(), ZoneId.of("UTC"),
        Clock.fixed(Instant.parse("2026-08-02T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void laPeriodeEstLueDansLeFuseauDeLEcoleEtAuEstCompris() {
    // Étant donné une page vide
    when(journal.rechercher(any(), any())).thenReturn(Page.empty());

    // Quand l'auditeur de SJI filtre juillet, avec des champs vides et une page négative
    FiltreAudit filtre = new FiltreAudit(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31),
        PAUL, " ", "", null, 3401L, "  sji24-0157 ", null);
    ContexteEcole.executerPour(SJI, () -> service.rechercher(filtre, -1));

    // Alors les bornes sont minuit à Douala (UTC+1), la fin exclue le 1er août ; 50 par page
    ArgumentCaptor<CriteresJournal> criteres = ArgumentCaptor.forClass(CriteresJournal.class);
    ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
    verify(journal).rechercher(criteres.capture(), page.capture());
    assertThat(criteres.getValue()).isEqualTo(new CriteresJournal(SJI,
        LocalDateTime.of(2026, 6, 30, 23, 0), LocalDateTime.of(2026, 7, 31, 23, 0), PAUL, null,
        null, null, 3401L, "sji24-0157", null, null));
    assertThat(page.getValue()).isEqualTo(PageRequest.of(0, ConsultationJournalImpl.TAILLE_PAGE));
  }

  @Test
  void uneEntreeDonneSonAuteurEtLeLibelleDeSonAction() {
    JournalAudit entree = avecId(decision(SJI, PAUL, 3401L, JUILLET), 88001L);
    when(journal.rechercher(any(), any())).thenReturn(new PageImpl<>(List.of(entree)));

    Page<EntreeAudit> page = ContexteEcole.executerPour(SJI,
        () -> service.rechercher(FiltreAudit.vide(), 0));

    EntreeAudit vue = page.getContent().getFirst();
    assertThat(vue.auteur()).isEqualTo("Paul NGONO");
    assertThat(vue.libelleAction()).isEqualTo("Décision du jury");
    assertThat(vue.categorieAction()).isEqualTo(CategorieAction.DELIBERATION);
    assertThat(vue.dateAction()).isEqualTo(Instant.parse("2026-07-10T09:30:00Z"));
    assertThat(vue.deliberationId()).isEqualTo(3401L);
  }

  @Test
  void laCategorieDevientLaListeDesCodesDuCatalogue() {
    when(journal.rechercher(any(), any())).thenReturn(new PageImpl<>(List.of()));
    // Quand l'auditeur filtre « Délibération », puis « Autre »
    ContexteEcole.executerPour(SJI,
        () -> service.rechercher(filtreCategorie(CategorieAction.DELIBERATION), 0));
    ContexteEcole.executerPour(SJI,
        () -> service.rechercher(filtreCategorie(CategorieAction.AUTRE), 0));

    ArgumentCaptor<CriteresJournal> criteres = ArgumentCaptor.forClass(CriteresJournal.class);
    verify(journal, times(2)).rechercher(criteres.capture(), any());
    // Alors « Délibération » admet ses codes, et seulement eux
    CriteresJournal deliberation = criteres.getAllValues().get(0);
    assertThat(deliberation.actionsParmi()).contains("DECISION_JURY")
        .doesNotContain("CONNEXION_ECHOUEE", "JOURNAL_EXPORTE");
    assertThat(deliberation.actionsHors()).isNull();
    // Et « Autre » exclut les codes des trois autres catégories
    CriteresJournal autre = criteres.getAllValues().get(1);
    assertThat(autre.actionsParmi()).isNull();
    assertThat(autre.actionsHors()).contains("DECISION_JURY", "CONNEXION_ECHOUEE")
        .doesNotContain("JOURNAL_EXPORTE");
  }

  private static FiltreAudit filtreCategorie(CategorieAction categorie) {
    return new FiltreAudit(null, null, null, null, null, null, null, null, categorie);
  }

  @Test
  void unePeriodeALEnversEstRefusee() {
    FiltreAudit filtre = new FiltreAudit(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 7, 1),
        null, null, null, null, null, null, null);

    assertThatThrownBy(() -> ContexteEcole.executerPour(SJI,
        () -> service.rechercher(filtre, 0)))
        .extracting("code").isEqualTo(ConsultationJournalImpl.PERIODE_INVALIDE);
  }

  @Test
  void unCompteSansEcoleNeVoitQueLesEntreesSansEcole() {
    when(journal.rechercher(any(), any())).thenReturn(Page.empty());

    service.rechercher(FiltreAudit.vide(), 0);

    ArgumentCaptor<CriteresJournal> criteres = ArgumentCaptor.forClass(CriteresJournal.class);
    verify(journal).rechercher(criteres.capture(), any());
    assertThat(criteres.getValue().ecoleId()).isNull();
    verify(ecoles, never()).infos(any());
  }

  @Test
  void leDetailDonneLesValeursEnJsonEtLHistoriqueDeLObjet() {
    // Étant donné une décision et une décision antérieure sur le même dossier
    JournalAudit entree = avecId(decision(SJI, PAUL, 3401L, JUILLET), 88001L);
    JournalAudit precedente = avecId(decision(SJI, PAUL, 3401L, JUILLET.minusDays(1)), 87001L);
    when(journal.findById(88001L)).thenReturn(Optional.of(entree));
    when(journal.rechercher(eq(CriteresJournal.objet(SJI, "SituationAcademique", 5501L)),
        any())).thenReturn(new PageImpl<>(List.of(entree, precedente)));

    // Quand on l'ouvre
    DetailEntreeAudit detail = ContexteEcole.executerPour(SJI, () -> service.lire(88001L));

    // Alors les valeurs sont des objets JSON et l'historique suit l'objet
    assertThat(detail.ancienneValeur().get("decision").asString()).isEqualTo("SOUS_CONDITION");
    assertThat(detail.nouvelleValeur().get("decision").asString()).isEqualTo("ADMIS");
    assertThat(detail.historique()).extracting(EntreeAudit::id).containsExactly(88001L, 87001L);
    assertThat(detail.entree().auteur()).isEqualTo("Paul NGONO");
  }

  @Test
  void uneValeurIllisibleEstRendueCommeTexteEtSansObjetPasDHistorique() {
    JournalAudit connexion = avecId(JournalAudit.action("CONNEXION_ECHOUEE", JUILLET)
        .valeurs(null, "pas du json {").auteur(null, SJI, "10.0.0.1").construire(), 1L);
    when(journal.findById(1L)).thenReturn(Optional.of(connexion));

    DetailEntreeAudit detail = ContexteEcole.executerPour(SJI, () -> service.lire(1L));

    assertThat(detail.ancienneValeur()).isNull();
    assertThat(detail.nouvelleValeur().asString()).isEqualTo("pas du json {");
    assertThat(detail.historique()).isEmpty();
    assertThat(detail.entree().auteur()).isNull();
    verify(journal, never()).rechercher(any(), any());
  }

  @Test
  void uneEntreeDUneAutreEcoleEstIntrouvable() {
    when(journal.findById(88001L))
        .thenReturn(Optional.of(avecId(decision(9L, PAUL, 3401L, JUILLET), 88001L)));

    assertThatThrownBy(() -> ContexteEcole.executerPour(SJI, () -> service.lire(88001L)))
        .extracting("code").isEqualTo("RESSOURCE_INTROUVABLE");
  }

  @Test
  void lExportContientLesEntreesFiltreesEtEstJournalise() throws Exception {
    // Étant donné deux entrées de juillet, dont une valeur plus longue qu'une cellule Excel
    JournalAudit longue = JournalAudit.action("NOTE_REMPLACEE", JUILLET)
        .valeurs("x".repeat(ClasseurJournal.CELLULE_MAX + 10), null)
        .auteur(PAUL, SJI, "196.168.12.4").construire();
    when(journal.toutes(any())).thenReturn(List.of(decision(SJI, PAUL, 3401L, JUILLET),
        longue, classeCreee(SJI, null, JUILLET)));
    FiltreAudit juillet = new FiltreAudit(LocalDate.of(2026, 7, 1), null, null, null, null,
        null, null, null, null);

    // Quand on exporte
    FichierExport fichier = ContexteEcole.executerPour(SJI, () -> service.exporter(juillet));

    // Alors le nom donne l'école et la période (fin : aujourd'hui à Douala)
    assertThat(fichier.nom()).isEqualTo("journal-audit-SJI-2026-07-01_2026-08-02.xlsx");
    // Et chaque entrée est une ligne, dates à Douala, valeur trop longue tronquée
    try (ReadableWorkbook classeur =
        new ReadableWorkbook(new ByteArrayInputStream(fichier.contenu()))) {
      List<Row> lignes = classeur.getFirstSheet().read();
      assertThat(lignes).hasSize(4);
      assertThat(lignes.get(0).getCellText(0)).isEqualTo("Date et heure");
      assertThat(lignes.get(1).getCellAsDate(0)).contains(LocalDateTime.of(2026, 7, 10, 10, 30));
      assertThat(lignes.get(1).getCellText(1)).isEqualTo("Paul NGONO");
      assertThat(lignes.get(1).getCellText(4)).isEqualTo("Décision du jury");
      assertThat(lignes.get(1).getCellText(7)).isEqualTo("3401");
      assertThat(lignes.get(2).getCellText(10)).hasSize(ClasseurJournal.CELLULE_MAX).endsWith("…");
      assertThat(lignes.get(3).getCellText(4)).isEqualTo("Classe créée");
      assertThat(lignes.get(3).getCellText(1)).isEmpty();
    }
    // Et l'export laisse une entrée JOURNAL_EXPORTE
    verify(audit).journaliser(eq(ConsultationJournalImpl.JOURNAL_EXPORTE), isNull(), isNull(),
        isNull(), eq("3 entrée(s) exportée(s)"), isNull(), isNull(),
        eq(Map.of("filtres", juillet, "lignes", 3)));
  }

  @Test
  void lExportDUnCompteSansEcolePorteLeNomDeLaPlateforme() {
    when(journal.toutes(any())).thenReturn(List.of());
    FiltreAudit filtre = new FiltreAudit(null, LocalDate.of(2026, 7, 31), null, null, null,
        null, null, null, null);

    assertThat(service.exporter(filtre).nom())
        .isEqualTo("journal-audit-PLATEFORME-origine_2026-07-31.xlsx");
  }

  @Test
  void leCatalogueEstCeluiDesActionsConnues() {
    assertThat(service.actions()).isEqualTo(CatalogueActions.toutes());
  }
}
