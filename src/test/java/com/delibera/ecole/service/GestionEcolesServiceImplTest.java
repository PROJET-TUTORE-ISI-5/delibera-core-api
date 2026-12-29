package com.delibera.ecole.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.audit.service.StatistiquesAudit;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.deliberation.service.VolumesDeliberations;
import com.delibera.documents.service.VolumesDocuments;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.domaine.StatutEcole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.service.VuesEcole.NouvelAdministrateur;
import com.delibera.ecole.service.VuesEcole.EcoleVue;
import com.delibera.ecole.service.VuesEcole.NouvelleEcole;
import com.delibera.ecole.service.VuesEcole.UtilisationPlateforme;
import com.delibera.securite.service.ComptesEcoles;
import com.delibera.securite.service.ComptesEcoles.NombreComptes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

/** CU15 : création, modification, suspension, réactivation et tableau de bord. */
class GestionEcolesServiceImplTest {

  /** 7 décembre 2026, 23 h 30 UTC : déjà le 8 décembre à Douala (UTC+1). */
  private static final Instant MAINTENANT = Instant.parse("2026-12-07T23:30:00Z");
  private static final NouvelAdministrateur ADMIN =
      new NouvelAdministrateur("admin@sji.test", "Awa", "Ndongo");

  private EcoleRepository ecoles;
  private ComptesEcoles comptes;
  private AuditService audit;
  private StatistiquesAudit statistiques;
  private VolumesDeliberations deliberations;
  private GestionEcolesServiceImpl service;

  @BeforeEach
  void preparer() {
    ecoles = mock(EcoleRepository.class);
    when(ecoles.saveAndFlush(any())).thenAnswer(i -> {
      Ecole ecole = i.getArgument(0);
      ReflectionTestUtils.setField(ecole, "id", 3L);
      return ecole;
    });
    comptes = mock(ComptesEcoles.class);
    when(comptes.comptes(any())).thenReturn(NombreComptes.AUCUN);
    audit = mock(AuditService.class);
    statistiques = mock(StatistiquesAudit.class);
    deliberations = mock(VolumesDeliberations.class);
    service = new GestionEcolesServiceImpl(ecoles, comptes, audit, statistiques,
        mock(LogosEcole.class),
        new GestionEcolesServiceImpl.Volumes(deliberations, mock(VolumesDocuments.class)),
        Clock.fixed(MAINTENANT, ZoneOffset.UTC));
  }

  @Test
  void creerUneEcoleCreeAussiSonAdministrateur() {
    EcoleVue ecole = service.creer(new NouvelleEcole(" sji ", "Saint-Jean Ingénieur", "SJI",
        null, true), ADMIN);

    assertThat(ecole.code()).isEqualTo("SJI");
    assertThat(ecole.statut()).isEqualTo(StatutEcole.ACTIVE);
    assertThat(ecole.fuseauHoraire()).isEqualTo(VuesEcole.FUSEAU_PAR_DEFAUT);
    assertThat(ecole.dateAdhesion()).isEqualTo(LocalDate.of(2026, 12, 8));
    verify(comptes).exigerAdresseAdministrateur("admin@sji.test");
    verify(comptes).creerAdministrateurInitial(3L, "admin@sji.test", "Awa", "Ndongo");
    verify(audit).journaliser(eq("ECOLE_CREEE"), eq("Ecole"), eq(3L), isNull(), eq("SJI"),
        isNull(), isNull(), any());
  }

  @Test
  void unCodeDejaPrisOuUneAdresseDejaPriseNeCreentRien() {
    when(ecoles.existsByCode("SJI")).thenReturn(true);
    assertThatThrownBy(() -> service.creer(
        new NouvelleEcole("sji", "Saint-Jean", "SJI", null, false), ADMIN))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("CODE_ECOLE_DEJA_UTILISE"));

    doThrow(new ConflitException("EMAIL_DEJA_UTILISE", "pris"))
        .when(comptes).exigerAdresseAdministrateur(anyString());
    assertThatThrownBy(() -> service.creer(
        new NouvelleEcole("SJM", "Saint-Jean", "SJM", null, false), ADMIN))
        .isInstanceOf(ConflitException.class);
    verify(ecoles, never()).saveAndFlush(any());
  }

  @Test
  void unFuseauInconnuEstRefuse() {
    assertThatThrownBy(() -> service.creer(
        new NouvelleEcole("SJI", "Saint-Jean", "SJI", "Afrique/Douala", false), ADMIN))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("FUSEAU_HORAIRE_INVALIDE"));
  }

  @Test
  void modifierNeJournaliseQueSiQuelqueChoseChange() {
    Ecole sjm = ecole();
    when(ecoles.findById(5L)).thenReturn(Optional.of(sjm));

    service.modifier(5L, null, null, null);
    verify(audit, never()).journaliser(anyString(), anyString(), any(), any(), any(), any(),
        any(), any());

    EcoleVue apres = service.modifier(5L, "Saint-Jean Management School", null, true);
    assertThat(apres.nom()).isEqualTo("Saint-Jean Management School");
    assertThat(apres.doubleAuthentification()).isTrue();
    verify(audit).journaliser(eq("ECOLE_MODIFIEE"), eq("Ecole"), eq(5L), isNull(), eq("SJM"),
        isNull(), any(), any());
  }

  @Test
  void suspendreExigeUnMotifEtRevoqueLesSessions() {
    Ecole sjm = ecole();
    when(ecoles.findById(5L)).thenReturn(Optional.of(sjm));
    when(comptes.revoquerSessions(5L)).thenReturn(4);

    assertThatThrownBy(() -> service.suspendre(5L, " "))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("MOTIF_OBLIGATOIRE"));
    verify(comptes, never()).revoquerSessions(any());

    assertThat(service.suspendre(5L, " Contrat échu ").statut())
        .isEqualTo(StatutEcole.SUSPENDUE);
    verify(audit).journaliser("ECOLE_SUSPENDUE", "Ecole", 5L, null,
        "SJM ; 4 session(s) fermée(s)", "Contrat échu", null, null);

    // Une seconde suspension ne refait rien.
    service.suspendre(5L, "Encore");
    verify(comptes).revoquerSessions(5L);

    assertThat(service.reactiver(5L).statut()).isEqualTo(StatutEcole.ACTIVE);
    verify(audit).journaliser("ECOLE_REACTIVEE", "Ecole", 5L, null, "SJM", null, null, null);
  }

  @Test
  void laListeDonneLesComptesDeChaqueEcoleEnUneSeuleLecture() {
    Ecole sjm = ecole();
    Ecole sji = new Ecole("SJI", "Saint-Jean Ingénieur", "SJI", "Africa/Douala", true,
        LocalDate.of(2026, 9, 1));
    ReflectionTestUtils.setField(sji, "id", 6L);
    when(ecoles.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(sji, sjm)));
    when(comptes.comptesParEcole()).thenReturn(Map.of(5L, new NombreComptes(2, 1, 1)));

    List<EcoleVue> liste = service.lister(PageRequest.of(0, 20)).getContent();

    assertThat(liste).extracting(e -> e.comptes().total()).containsExactly(0L, 4L);
    assertThat(liste.get(1).comptes().actifs()).isEqualTo(2);
    verify(comptes).comptesParEcole();
    verify(comptes, never()).comptes(any());
  }

  @Test
  void uneEcoleSeuleDonneAussiSesComptes() {
    when(ecoles.findById(5L)).thenReturn(Optional.of(ecole()));
    when(comptes.comptes(5L)).thenReturn(new NombreComptes(3, 0, 1));

    assertThat(service.lire(5L).comptes().total()).isEqualTo(4);
  }

  @Test
  void leTableauDeBordCompteParMoisSansDonneeAcademique() {
    Ecole sjm = ecole();
    when(ecoles.findAll(any(Sort.class))).thenReturn(List.of(sjm));
    when(ecoles.countByStatut(StatutEcole.ACTIVE)).thenReturn(1L);
    when(comptes.comptesParEcole()).thenReturn(Map.of(5L, new NombreComptes(2, 1, 0)));
    when(statistiques.connexionsParEcoleEtMois(any())).thenReturn(
        Map.of(5L, Map.of(YearMonth.of(2026, 12), 7L, YearMonth.of(2026, 10), 2L)));
    when(deliberations.parEcoleEtStatut()).thenReturn(
        Map.of(5L, Map.of("EN_SEANCE", 2L, "ROUVERTE", 1L, "CLOTUREE", 4L)));

    UtilisationPlateforme utilisation = service.utilisationPlateforme(3);

    assertThat(utilisation.mois()).containsExactly(YearMonth.of(2026, 10),
        YearMonth.of(2026, 11), YearMonth.of(2026, 12));
    assertThat(utilisation.ecolesParStatut()).containsEntry(StatutEcole.ACTIVE, 1L)
        .containsEntry(StatutEcole.SUSPENDUE, 0L);
    assertThat(utilisation.ecoles()).singleElement().satisfies(e -> {
      assertThat(e.connexionsParMois()).containsExactly(2L, 0L, 7L);
      assertThat(e.comptes().total()).isEqualTo(3);
      assertThat(e.deliberationsEnCours()).isEqualTo(3); // les clôturées ne comptent pas
    });
    verify(statistiques).connexionsParEcoleEtMois(
        LocalDate.of(2026, 10, 1).atStartOfDay());
    assertThatThrownBy(() -> service.utilisationPlateforme(25))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("NOMBRE_DE_MOIS_INVALIDE"));
  }

  private static Ecole ecole() {
    Ecole ecole = new Ecole("SJM", "Saint-Jean Management", "SJM", "Africa/Douala", false,
        LocalDate.of(2026, 9, 1));
    ReflectionTestUtils.setField(ecole, "id", 5L);
    return ecole;
  }
}
