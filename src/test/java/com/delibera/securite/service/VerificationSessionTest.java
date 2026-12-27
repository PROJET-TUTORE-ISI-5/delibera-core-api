package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.ecole.service.EcoleService;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.TypePerimetre;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class VerificationSessionTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 5, 9, 0);

  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-12-05T09:00:00Z"));
  private SessionUtilisateurRepository sessions;
  private EcoleService ecoles;
  private VerificationSession verification;
  private SessionUtilisateur session;
  private Utilisateur paul;

  @BeforeEach
  void preparer() {
    sessions = mock(SessionUtilisateurRepository.class);
    ecoles = mock(EcoleService.class);
    when(ecoles.estActive(7L)).thenReturn(true);
    paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", 7L);
    ReflectionTestUtils.setField(paul, "id", 1L);
    session = new SessionUtilisateur(paul, "a".repeat(64), T0, null, null);
    when(sessions.findById(10L)).thenReturn(Optional.of(session));
    verification = new VerificationSession(sessions, ecoles, ProprietesDeTest.SECURITE, horloge);
  }

  @Test
  void uneSessionOuverteEstAccepteeEtSonActiviteNotee() {
    horloge.avancer(Duration.ofMinutes(20));

    verification.verifier(10L, 1L);

    verify(sessions).enregistrerActivite(10L, T0.plusMinutes(20));
  }

  @Test
  void uneSessionInconnueOuDUnAutreCompteEstRefusee() {
    assertCode(() -> verification.verifier(99L, 1L), "SESSION_REVOQUEE");
    assertCode(() -> verification.verifier(10L, 2L), "SESSION_REVOQUEE");
  }

  @Test
  void uneSessionInactiveDepuisTrenteMinutesExpire() {
    horloge.avancer(Duration.ofMinutes(30));

    assertCode(() -> verification.verifier(10L, 1L), "SESSION_EXPIREE");
    verify(sessions, never()).enregistrerActivite(10L, T0.plusMinutes(30));
  }

  @Test
  void uneSessionRevoqueeEstRefusee() {
    session.revoquer();

    assertCode(() -> verification.verifier(10L, 1L), "SESSION_REVOQUEE");
  }

  @Test
  void uneEcoleSuspendueRevoqueLaSession() {
    when(ecoles.estActive(7L)).thenReturn(false);

    assertCode(() -> verification.verifier(10L, 1L), "SESSION_REVOQUEE");
    assertThat(session.isRevoquee()).isTrue();
  }

  @Test
  void lesPermissionsDesAffectationsValablesAujourdhuiSontRenvoyees() {
    // Étant donné un rôle valable et un rôle expiré la veille
    Role actuel = new Role("GESTION", "Gestion", 7L);
    actuel.accorder(new Permission("DONNEES_IMPORTER", "Importer", "M5"));
    actuel.accorder(new Permission("STATS_CONSULTER", "Statistiques", "M8"));
    Role expire = new Role("ANCIEN", "Ancien", 7L);
    expire.accorder(new Permission("AUDIT_CONSULTER", "Journal", "M9"));
    paul.affecter(actuel, TypePerimetre.ECOLE, null, LocalDate.of(2026, 9, 1), null);
    paul.affecter(expire, TypePerimetre.ECOLE, null, LocalDate.of(2026, 9, 1),
        LocalDate.of(2026, 12, 4));

    // Quand
    var permissions = verification.verifier(10L, 1L);

    // Alors seules celles du rôle valable sont accordées
    assertThat(permissions).containsExactlyInAnyOrder("DONNEES_IMPORTER", "STATS_CONSULTER");
  }

  @Test
  void seulsLesRolesDeLEcoleActiveDeLaSessionComptent() {
    // Étant donné Paul, aussi président dans l'école 8 (décision 0044)
    paul.inviter(8L, LocalDateTime.of(2026, 9, 1, 8, 0));
    paul.accepterInvitation(8L, LocalDateTime.of(2026, 9, 2, 8, 0));
    Role president = new Role("PRESIDENT", "Président", 8L);
    president.accorder(new Permission("DELIBERATION_STATUER", "Statuer", "M7"));
    paul.affecterDans(8L, president, TypePerimetre.ECOLE, null, LocalDate.of(2026, 9, 1), null);

    // Quand sa session travaille dans l'école 7, alors le rôle de l'école 8 ne compte pas
    assertThat(verification.verifier(10L, 1L)).isEmpty();
  }

  @Test
  void unRattachementDesactiveRevoqueLaSession() {
    paul.desactiver();

    assertCode(() -> verification.verifier(10L, 1L), "SESSION_REVOQUEE");
  }

  @Test
  void unCompteSansRoleNAAucunePermission() {
    assertThat(verification.verifier(10L, 1L)).isEmpty();
  }

  private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable appel,
      String code) {
    assertThatThrownBy(appel)
        .satisfies(e -> assertThat(((ExceptionMetier) e).getCode()).isEqualTo(code));
  }
}
