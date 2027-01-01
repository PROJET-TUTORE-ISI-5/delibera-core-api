package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.CycleResume;
import com.delibera.referentiel.service.NiveauResume;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class MonCompteServiceImplTest {

  private static final Long ECOLE = 7L;
  /** 23 h 30 UTC le 31 août : déjà le 1er septembre à Douala (UTC+1). */
  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-08-31T23:30:00Z"));

  private UtilisateurRepository utilisateurs;
  private EcoleService ecoles;
  private ReferentielService referentiel;
  private MonCompteServiceImpl service;
  private Utilisateur paul;
  private boolean doubleAuthentification;

  @BeforeEach
  void preparer() {
    utilisateurs = mock(UtilisateurRepository.class);
    ecoles = mock(EcoleService.class);
    referentiel = mock(ReferentielService.class);
    when(ecoles.estActive(ECOLE)).thenReturn(true);
    when(ecoles.infos(ECOLE)).thenAnswer(i -> Optional.of(new InfosEcole(ECOLE,
        "Saint Jean Ingénieur", "SJI", "Africa/Douala", true, doubleAuthentification)));
    when(referentiel.cycle(20L)).thenReturn(Optional.of(new CycleResume(20L, "ING", "Ingénieur")));
    when(referentiel.niveau(30L)).thenReturn(
        Optional.of(new NiveauResume(30L, "ING3", "Ing 3", 20L, "Ingénieur")));

    paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", ECOLE);
    ReflectionTestUtils.setField(paul, "id", 1L);
    ReflectionTestUtils.setField(paul, "creeLe", LocalDateTime.of(2026, 8, 1, 8, 0));
    paul.changerMotDePasse("empreinte", LocalDateTime.of(2026, 8, 2, 9, 15));
    when(utilisateurs.findById(1L)).thenReturn(Optional.of(paul));

    service = new MonCompteServiceImpl(utilisateurs, ecoles, referentiel,
        ProprietesDeTest.SECURITE, new MonCompteServiceImpl.Dependances(
            mock(com.delibera.securite.repository.SessionUtilisateurRepository.class),
            mock(com.delibera.securite.repository.JetonUtilisateurRepository.class),
            mock(org.springframework.security.crypto.password.PasswordEncoder.class),
            mock(PolitiqueMotDePasse.class),
            mock(com.delibera.commun.chiffrement.ChiffrementAes.class),
            mock(com.delibera.audit.service.AuditService.class),
            mock(com.delibera.notification.service.NotificationService.class),
            mock(AppartenanceJury.class)),
        horloge);
  }

  @Test
  void leCompteDonneSonProfilSesRolesValablesEtSesPermissions() {
    // Étant donné un rôle qui commence aujourd'hui à Douala, un rôle en cours et un rôle échu
    Role gestionnaire = role("GESTIONNAIRE", "Gestionnaire académique",
        "DONNEES_IMPORTER", "STATS_CONSULTER");
    Role auditeur = role("AUDITEUR", "Auditeur", "AUDIT_CONSULTER", "STATS_CONSULTER");
    Role ancien = role("ANCIEN", "Ancien rôle", "REGLE_GERER");
    paul.affecter(gestionnaire, TypePerimetre.NIVEAU, 30L, LocalDate.of(2026, 9, 1), null);
    paul.affecter(auditeur, TypePerimetre.CYCLE, 20L, LocalDate.of(2026, 1, 1),
        LocalDate.of(2026, 12, 31));
    paul.affecter(ancien, TypePerimetre.ECOLE, null, LocalDate.of(2025, 1, 1),
        LocalDate.of(2025, 12, 31));

    // Quand
    CompteCourant compte = service.lire(1L);

    // Alors
    assertThat(compte.prenom()).isEqualTo("Paul");
    assertThat(compte.email()).isEqualTo("paul@sji.cm");
    assertThat(compte.creeLe()).isEqualTo(Instant.parse("2026-08-01T08:00:00Z"));
    assertThat(compte.motDePasseModifieLe()).isEqualTo(Instant.parse("2026-08-02T09:15:00Z"));
    assertThat(compte.ecole()).isEqualTo(new CompteCourant.Ecole(ECOLE, "Saint Jean Ingénieur",
        "SJI", null, null));
    assertThat(compte.administrateurPlateforme()).isFalse();
    // Le rôle qui commence le 1er septembre compte : c'est déjà ce jour à Douala.
    assertThat(compte.roles()).extracting(CompteCourant.Affectation::code)
        .containsExactly("AUDITEUR", "GESTIONNAIRE");
    assertThat(compte.roles()).extracting(a -> a.perimetre().libelle())
        .containsExactly("Ingénieur", "Ing 3 · Ingénieur");
    assertThat(compte.permissions())
        .containsExactly("AUDIT_CONSULTER", "DONNEES_IMPORTER", "STATS_CONSULTER");
    assertThat(compte.jurys()).isEmpty();
    assertThat(compte.doubleAuthentification())
        .isEqualTo(new CompteCourant.DoubleAuthentification(false, null));
  }

  @Test
  void unPerimetreDisparuGardeSonIdentifiantSansLibelle() {
    // Étant donné une affectation sur un cycle que M3 ne connaît plus
    paul.affecter(role("AUDITEUR", "Auditeur", "AUDIT_CONSULTER"), TypePerimetre.CYCLE, 99L,
        LocalDate.of(2026, 1, 1), null);
    when(referentiel.cycle(99L)).thenReturn(Optional.empty());

    // Quand
    CompteCourant compte = service.lire(1L);

    // Alors
    assertThat(compte.roles()).singleElement().satisfies(a -> {
      assertThat(a.perimetre().id()).isEqualTo(99L);
      assertThat(a.perimetre().libelle()).isNull();
    });
  }

  @Test
  void laDoubleAuthentificationExigeeEtEnregistreeEstIndiquee() {
    // Étant donné une école qui exige la double authentification et une application confirmée
    doubleAuthentification = true;
    paul.preparerSecretTotp("secret-chiffre");
    paul.confirmerSecretTotp(LocalDateTime.of(2026, 8, 3, 10, 0));

    // Quand
    CompteCourant compte = service.lire(1L);

    // Alors
    assertThat(compte.doubleAuthentification()).isEqualTo(
        new CompteCourant.DoubleAuthentification(true,
            Instant.parse("2026-08-03T10:00:00Z")));
  }

  @Test
  void unCompteDisparuFermeLaSession() {
    // Étant donné aucun compte 2 en base
    // Quand on lit le compte 2, ou sans identifiant
    // Alors la session est considérée comme fermée
    assertThatThrownBy(() -> service.lire(2L))
        .satisfies(e -> assertThat(((ExceptionMetier) e).getCode())
            .isEqualTo("SESSION_REVOQUEE"));
    assertThatThrownBy(() -> service.lire(null)).isInstanceOf(ExceptionMetier.class);
  }

  private static Role role(String code, String libelle, String... permissions) {
    Role role = new Role(code, libelle, ECOLE);
    for (String permission : permissions) {
      role.accorder(new Permission(permission, permission, "M1"));
    }
    return role;
  }
}
