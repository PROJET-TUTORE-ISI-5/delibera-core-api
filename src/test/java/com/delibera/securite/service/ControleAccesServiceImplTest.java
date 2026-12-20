package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.QualiteJury;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/** Algorithme A8 : école, périmètre des affectations, administrateur de la plateforme. */
class ControleAccesServiceImplTest {

  private static final Long SJI = 7L;
  private static final Long LICENCE = 20L;
  private static final Long MASTER = 21L;
  private static final Long L3 = 30L;

  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-12-05T09:00:00Z"));
  private UtilisateurRepository utilisateurs;
  private AuditService audit;
  private ControleAccesServiceImpl controle;
  private Role gestion;

  @BeforeEach
  void preparer() {
    utilisateurs = mock(UtilisateurRepository.class);
    audit = mock(AuditService.class);
    controle = new ControleAccesServiceImpl(utilisateurs, mock(EcoleService.class), audit,
        ProprietesDeTest.SECURITE, horloge);
    gestion = new Role("GESTION", "Gestion", SJI);
    gestion.accorder(new Permission("PREDELIB_LANCER", "Pré-délibération", "M7"));
  }

  @AfterEach
  void nettoyer() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void unGestionnaireDuCycleLicenceEstRefuseSurLeCycleMasterEtLeRefusEstJournalise() {
    // Étant donné un gestionnaire limité au cycle Licence
    connecter(compte(1L, SJI, TypePerimetre.CYCLE, LICENCE));

    // Quand / Alors
    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.cycle(SJI, MASTER)))
        .isInstanceOf(AccesRefuseException.class);
    verify(audit).journaliserHorsTransaction(eq("REFUS_ACCES"), eq("Utilisateur"), eq(1L),
        isNull(), anyString(), isNull(), isNull(), isNull());
  }

  @Test
  void uneAffectationSurLeCycleCouvreSesNiveaux() {
    connecter(compte(1L, SJI, TypePerimetre.CYCLE, LICENCE));

    assertThatCode(() -> controle.verifier("PREDELIB_LANCER", Cible.niveau(SJI, LICENCE, L3)))
        .doesNotThrowAnyException();
    verify(audit, never()).journaliserHorsTransaction(anyString(), anyString(), anyLong(), any(),
        anyString(), any(), any(), any());
  }

  @Test
  void uneAffectationSurUnNiveauNeCouvrePasTouteLEcole() {
    connecter(compte(1L, SJI, TypePerimetre.NIVEAU, L3));

    assertThatCode(() -> controle.verifier("PREDELIB_LANCER", Cible.niveau(SJI, LICENCE, L3)))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void uneCibleDUneAutreEcoleEstRefusee() {
    connecter(compte(1L, SJI, TypePerimetre.ECOLE, null));

    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.ecole(99L)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void uneCibleSansEcoleVautLEcoleDeLUtilisateur() {
    connecter(compte(1L, SJI, TypePerimetre.ECOLE, null));

    assertThatCode(() -> controle.verifier("PREDELIB_LANCER", new Cible(null, null, null, null)))
        .doesNotThrowAnyException();
  }

  @Test
  void unePermissionNonAccordeeEstRefusee() {
    connecter(compte(1L, SJI, TypePerimetre.ECOLE, null));

    assertThatThrownBy(() -> controle.verifier("DELIB_VALIDER", Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void uneAffectationExpireeNeDonneRien() {
    Utilisateur paul = new Utilisateur("paul@sji.test", "Paul", "Mbida", SJI);
    ReflectionTestUtils.setField(paul, "id", 1L);
    paul.affecter(gestion, TypePerimetre.ECOLE, null, LocalDate.of(2026, 1, 1),
        LocalDate.of(2026, 12, 4));
    connecter(paul);

    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void lAdministrateurDeLaPlateformeEstRefuseSurToutePermissionAcademique() {
    // Étant donné un administrateur de la plateforme
    Role plateforme = mock(Role.class);
    when(plateforme.getEcoleId()).thenReturn(null);
    Utilisateur admin = new Utilisateur("admin@plateforme.test", "Ada", "Min", null);
    ReflectionTestUtils.setField(admin, "id", 2L);
    when(plateforme.accorde(Permission.ECOLE_GERER)).thenReturn(true);
    admin.affecter(plateforme, TypePerimetre.ECOLE, null, LocalDate.of(2026, 1, 1), null);
    connecter(admin);

    // Quand / Alors
    assertThatThrownBy(() -> controle.verifier("DOSSIER_CONSULTER", Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
    assertThatCode(() -> controle.verifier(Permission.ECOLE_GERER, null))
        .doesNotThrowAnyException();
  }

  @Test
  void lAdministrateurDeLaPlateformeConsulteLeJournalSansEcoleSeulement() {
    // Étant donné un administrateur de la plateforme dont le rôle accorde AUDIT_CONSULTER
    Role plateforme = mock(Role.class);
    when(plateforme.getEcoleId()).thenReturn(null);
    Utilisateur admin = new Utilisateur("admin@plateforme.test", "Ada", "Min", null);
    ReflectionTestUtils.setField(admin, "id", 2L);
    when(plateforme.accorde(Permission.ECOLE_GERER)).thenReturn(true);
    when(plateforme.accorde(Permission.AUDIT_CONSULTER)).thenReturn(true);
    admin.affecter(plateforme, TypePerimetre.ECOLE, null, LocalDate.of(2026, 1, 1), null);
    connecter(admin);

    // Quand il consulte le journal de la plateforme, alors c'est permis
    assertThatCode(() -> controle.verifier(Permission.AUDIT_CONSULTER, null))
        .doesNotThrowAnyException();
    // Mais le journal d'une école lui reste fermé (BNF13)
    assertThatThrownBy(() -> controle.verifier(Permission.AUDIT_CONSULTER, Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void sansUtilisateurConnecteLAccesEstRefuse() {
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.ecole(SJI)))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void unMembreDuJuryNAQueSesDroitsDeJurySurSaSeuleDeliberation() {
    // Étant donné un compte sans rôle, membre du jury de la délibération 40, président de la 41
    controle = new ControleAccesServiceImpl(utilisateurs, mock(EcoleService.class), audit,
        ProprietesDeTest.SECURITE, horloge, (u, d) -> u.equals(3L) && d.equals(40L)
            ? Optional.of(QualiteJury.MEMBRE)
            : u.equals(3L) && d.equals(41L) ? Optional.of(QualiteJury.PRESIDENT)
            : Optional.empty());
    Utilisateur jure = new Utilisateur("jure@sji.test", "Jean", "Juré", SJI);
    ReflectionTestUtils.setField(jure, "id", 3L);
    connecter(jure);

    // Alors il statue sur la 40, sans pouvoir la valider, et n'a rien sur la 42
    assertThatCode(() -> controle.verifier("DOSSIER_STATUER", jury(40L)))
        .doesNotThrowAnyException();
    assertThatThrownBy(() -> controle.verifier("DELIB_VALIDER", jury(40L)))
        .isInstanceOf(AccesRefuseException.class);
    assertThatThrownBy(() -> controle.verifier("DOSSIER_CONSULTER", jury(42L)))
        .isInstanceOf(AccesRefuseException.class);
    assertThat(controle.estAutorise("DELIB_VALIDER", jury(41L))).isTrue();
    assertThat(controle.estAutorise("PREDELIB_LANCER", jury(41L))).isFalse();
    // Hors délibération, la qualité de jury ne donne rien
    assertThat(controle.estAutorise("DOSSIER_CONSULTER", Cible.niveau(SJI, LICENCE, L3)))
        .isFalse();
  }

  @Test
  void unePanneDuJournalLaisseLeRefusEn403() {
    connecter(compte(1L, SJI, TypePerimetre.CYCLE, LICENCE));
    doThrow(new IllegalStateException("journal indisponible")).when(audit)
        .journaliserHorsTransaction(anyString(), anyString(), anyLong(), any(), anyString(),
            any(), any(), any());

    assertThatThrownBy(() -> controle.verifier("PREDELIB_LANCER", Cible.cycle(SJI, MASTER)))
        .isInstanceOf(AccesRefuseException.class);
  }

  private static Cible jury(Long deliberationId) {
    return Cible.deliberation(SJI, LICENCE, L3, deliberationId);
  }

  private Utilisateur compte(Long id, Long ecoleId, TypePerimetre type, Long perimetreId) {
    Utilisateur utilisateur = new Utilisateur("compte" + id + "@sji.test", "Awa", "Ndongo",
        ecoleId);
    ReflectionTestUtils.setField(utilisateur, "id", id);
    utilisateur.affecter(gestion, type, perimetreId, LocalDate.of(2026, 9, 1), null);
    return utilisateur;
  }

  private void connecter(Utilisateur utilisateur) {
    when(utilisateurs.findById(utilisateur.getId())).thenReturn(Optional.of(utilisateur));
    SecurityContextHolder.getContext().setAuthentication(
        new TestingAuthenticationToken(utilisateur.getId().toString(), null));
  }
}
