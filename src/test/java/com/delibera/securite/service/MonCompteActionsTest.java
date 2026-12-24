package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.chiffrement.ChiffrementProprietes;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.service.NotificationService;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

/** Actions de « Mon compte » : mot de passe, application d'authentification, sessions. */
class MonCompteActionsTest {

  private static final Long ECOLE = 7L;
  private static final String ACTUEL = "Actuel2026Xy";
  private static final String NOUVEAU = "Nouveau2026Zw";
  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 7, 9, 0);

  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-12-07T09:00:00Z"));
  private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder(4);
  private final ChiffrementAes chiffrement = new ChiffrementAes(new ChiffrementProprietes(
      Base64.getEncoder().encodeToString("cle-aes-256-reservee-aux-tests!!".getBytes())));
  private final List<SessionUtilisateur> sessionsEnBase = new ArrayList<>();

  private AuditService audit;
  private NotificationService notifications;
  private MonCompteServiceImpl service;
  private Utilisateur paul;

  @BeforeEach
  void preparer() {
    UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
    EcoleService ecoles = mock(EcoleService.class);
    when(ecoles.infos(ECOLE)).thenReturn(Optional.of(new InfosEcole(ECOLE, "École d'exemple",
        "EDE", "Africa/Douala", true, true)));
    audit = mock(AuditService.class);
    notifications = mock(NotificationService.class);
    SessionUtilisateurRepository sessions = mock(SessionUtilisateurRepository.class);
    when(sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(any()))
        .thenAnswer(i -> sessionsEnBase.stream()
            .filter(s -> s.getUtilisateur().getId().equals(i.getArgument(0))
                && !s.isRevoquee())
            .toList());

    paul = new Utilisateur("p.mbida@ecole.test", "Paul", "Mbida", ECOLE);
    ReflectionTestUtils.setField(paul, "id", 1L);
    paul.changerMotDePasse(encodeur.encode(ACTUEL), T0.minusDays(30));
    when(utilisateurs.findById(1L)).thenReturn(Optional.of(paul));

    service = new MonCompteServiceImpl(utilisateurs, ecoles, mock(ReferentielService.class),
        ProprietesDeTest.SECURITE, new MonCompteServiceImpl.Dependances(sessions,
            mock(JetonUtilisateurRepository.class), encodeur,
            new PolitiqueMotDePasse(ProprietesDeTest.SECURITE, encodeur), chiffrement, audit,
            notifications, mock(AppartenanceJury.class)), horloge);
  }

  // --- Mot de passe ---

  @Test
  void changerSonMotDePasseFermeLesAutresSessionsEtGardeLaCourante() {
    // Étant donné trois sessions ouvertes, dont la courante (11)
    SessionUtilisateur courante = session(11L, paul);
    SessionUtilisateur autre = session(12L, paul);
    SessionUtilisateur troisieme = session(13L, paul);

    // Quand
    service.changerMotDePasse(1L, 11L, ACTUEL, NOUVEAU);

    // Alors
    assertThat(encodeur.matches(NOUVEAU, paul.getMotDePasseHache())).isTrue();
    assertThat(paul.getMotDePasseModifieLe()).isEqualTo(T0);
    assertThat(courante.isRevoquee()).isFalse();
    assertThat(autre.isRevoquee()).isTrue();
    assertThat(troisieme.isRevoquee()).isTrue();
    verify(audit).journaliser(eq("MOT_DE_PASSE_CHANGE"), eq("Utilisateur"), eq(1L), isNull(),
        anyString(), isNull(), isNull(), isNull());
  }

  @Test
  void unMotDePasseActuelFauxEstRefuseEtCompteDansLesEchecs() {
    SessionUtilisateur autre = session(12L, paul);

    assertCode(() -> service.changerMotDePasse(1L, 11L, "Faux2026Mdp", NOUVEAU),
        "MOT_DE_PASSE_ACTUEL_INCORRECT");

    assertThat(paul.getNbEchecs()).isEqualTo(1);
    assertThat(encodeur.matches(ACTUEL, paul.getMotDePasseHache())).isTrue();
    assertThat(autre.isRevoquee()).isFalse();
  }

  @Test
  void leCinquiemeEchecVerrouilleLeCompteEtPrevientLeTitulaire() {
    for (int i = 0; i < 4; i++) {
      assertCode(() -> service.changerMotDePasse(1L, 11L, "Faux2026Mdp", NOUVEAU),
          "MOT_DE_PASSE_ACTUEL_INCORRECT");
    }

    assertCode(() -> service.changerMotDePasse(1L, 11L, "Faux2026Mdp", NOUVEAU),
        "COMPTE_VERROUILLE");
    // Pendant le verrouillage, même le bon mot de passe n'est pas vérifié.
    assertCode(() -> service.changerMotDePasse(1L, 11L, ACTUEL, NOUVEAU), "COMPTE_VERROUILLE");

    assertThat(paul.estVerrouille(T0)).isTrue();
    verify(notifications).envoyer(any());
  }

  @Test
  void leNouveauMotDePasseSuitLaPolitique() {
    assertCode(() -> service.changerMotDePasse(1L, 11L, ACTUEL, "court"),
        "MOT_DE_PASSE_NON_CONFORME");
    assertCode(() -> service.changerMotDePasse(1L, 11L, ACTUEL, ACTUEL),
        "MOT_DE_PASSE_NON_CONFORME");
    assertThat(encodeur.matches(ACTUEL, paul.getMotDePasseHache())).isTrue();
  }

  // --- Application d'authentification ---

  @Test
  void changerDApplicationExigeUnCodeDeLActuelleQuiResteValableJusquALaConfirmation() {
    // Étant donné une application enregistrée
    String ancien = enregistrerApplication();

    // Quand on commence le changement avec un code de l'application actuelle
    EnrolementTotp nouvelle = service.demarrerChangementApplication(1L, code(ancien));

    // Alors l'ancien secret reste le seul valable tant que rien n'est confirmé
    assertThat(nouvelle.uri()).startsWith("otpauth://totp/").contains("EDE");
    assertThat(chiffrement.dechiffrer(paul.getSecretTotpChiffre())).isEqualTo(ancien);

    // Quand on confirme avec un code de la nouvelle
    service.confirmerChangementApplication(1L, code(nouvelle.secret()));

    // Alors la nouvelle remplace l'ancienne
    assertThat(chiffrement.dechiffrer(paul.getSecretTotpChiffre()))
        .isEqualTo(nouvelle.secret());
    assertThat(paul.getSecretTotpEnAttenteChiffre()).isNull();
    verify(audit).journaliser(eq("APPLICATION_AUTHENTIFICATION_CHANGEE"), eq("Utilisateur"),
        eq(1L), isNull(), isNull(), isNull(), isNull(), isNull());
  }

  @Test
  void sansCodeValideDeLApplicationActuelleLeChangementEstRefuse() {
    enregistrerApplication();

    assertCode(() -> service.demarrerChangementApplication(1L, "000000"), "CODE_INVALIDE");

    assertThat(paul.getSecretTotpEnAttenteChiffre()).isNull();
    assertThat(paul.getNbEchecs()).isEqualTo(1);
  }

  @Test
  void unCodeFauxDeLaNouvelleApplicationNeLaConfirmePas() {
    String ancien = enregistrerApplication();
    service.demarrerChangementApplication(1L, code(ancien));

    assertCode(() -> service.confirmerChangementApplication(1L, "000000"), "CODE_INVALIDE");

    assertThat(chiffrement.dechiffrer(paul.getSecretTotpChiffre())).isEqualTo(ancien);
  }

  @Test
  void sansApplicationEnregistreeIlNyARienAChanger() {
    assertCode(() -> service.demarrerChangementApplication(1L, "123456"),
        "AUCUNE_APPLICATION_AUTHENTIFICATION");
    assertCode(() -> service.confirmerChangementApplication(1L, "123456"),
        "ENROLEMENT_NON_DEMARRE");
  }

  @Test
  void unCompteSansApplicationLActiveDepuisMonCompte() {
    // Étant donné un compte qui se connecte avec le code par e-mail (décision 0038)
    EnrolementTotp nouvelle = service.demarrerActivationApplication(1L);

    // Alors rien ne change avant la confirmation
    assertThat(paul.aSecretTotp()).isFalse();
    assertCode(() -> service.confirmerChangementApplication(1L, "000000"), "CODE_INVALIDE");

    // Quand un code de la nouvelle application la confirme
    service.confirmerChangementApplication(1L, code(nouvelle.secret()));

    // Alors son code remplacera le code par e-mail
    assertThat(chiffrement.dechiffrer(paul.getSecretTotpChiffre())).isEqualTo(nouvelle.secret());
    verify(audit).journaliser(eq("APPLICATION_AUTHENTIFICATION_ENREGISTREE"), eq("Utilisateur"),
        eq(1L), isNull(), eq("Depuis « Mon compte »"), isNull(), isNull(), isNull());
  }

  @Test
  void avecUneApplicationLActivationRenvoieAuChangement() {
    enregistrerApplication();

    assertCode(() -> service.demarrerActivationApplication(1L), "APPLICATION_DEJA_ENREGISTREE");
  }

  // --- Sessions ---

  @Test
  void lesSessionsOuvertesSontListeesAvecLaCouranteMarquee() {
    session(11L, paul);
    SessionUtilisateur expiree = session(12L, paul);
    ReflectionTestUtils.setField(expiree, "derniereActivite", T0.minusMinutes(45));
    SessionUtilisateur fermee = session(13L, paul);
    fermee.revoquer();

    List<SessionOuverte> ouvertes = service.listerSessions(1L, 11L);

    assertThat(ouvertes).singleElement().satisfies(s -> {
      assertThat(s.id()).isEqualTo(11L);
      assertThat(s.courante()).isTrue();
      assertThat(s.appareil()).isEqualTo("Firefox");
      assertThat(s.ouverteLe()).isEqualTo(Instant.parse("2026-12-07T09:00:00Z"));
    });
  }

  @Test
  void fermerUneSessionLaRevoqueEtLaJournalise() {
    SessionUtilisateur autre = session(12L, paul);

    service.fermerSession(1L, 12L);

    assertThat(autre.isRevoquee()).isTrue();
    verify(audit).journaliser(eq("SESSION_FERMEE"), eq("Utilisateur"), eq(1L), isNull(),
        anyString(), isNull(), isNull(), isNull());
  }

  @Test
  void laSessionDUnAutreCompteEstIntrouvable() {
    Utilisateur awa = new Utilisateur("awa@ecole.test", "Awa", "Ndongo", ECOLE);
    ReflectionTestUtils.setField(awa, "id", 2L);
    SessionUtilisateur sessionDAwa = session(20L, awa);

    assertCode(() -> service.fermerSession(1L, 20L), "RESSOURCE_INTROUVABLE");
    assertThat(sessionDAwa.isRevoquee()).isFalse();
  }

  @Test
  void fermerLesAutresSessionsGardeLaCourante() {
    SessionUtilisateur courante = session(11L, paul);
    session(12L, paul);
    session(13L, paul);

    int fermees = service.fermerAutresSessions(1L, 11L);

    assertThat(fermees).isEqualTo(2);
    assertThat(courante.isRevoquee()).isFalse();
    assertThat(sessionsEnBase).filteredOn(SessionUtilisateur::isRevoquee).hasSize(2);
  }

  @Test
  void sansAutreSessionRienNEstJournalise() {
    session(11L, paul);

    assertThat(service.fermerAutresSessions(1L, 11L)).isZero();
    verify(audit, never()).journaliser(anyString(), anyString(), anyLong(), any(), any(), any(),
        any(), any());
  }

  // --- Outils ---

  private String enregistrerApplication() {
    String secret = Totp.nouveauSecret();
    paul.preparerSecretTotp(chiffrement.chiffrer(secret));
    paul.confirmerSecretTotp(T0.minusDays(10));
    return secret;
  }

  private String code(String secret) {
    return Totp.code(secret, horloge.instant());
  }

  private SessionUtilisateur session(Long id, Utilisateur utilisateur) {
    SessionUtilisateur session = new SessionUtilisateur(utilisateur, "%064d".formatted(id), T0,
        "192.0.2.10", "Firefox");
    ReflectionTestUtils.setField(session, "id", id);
    sessionsEnBase.add(session);
    return session;
  }

  private static void assertCode(ThrowingCallable appel, String code) {
    assertThatThrownBy(appel)
        .isInstanceOf(ExceptionMetier.class)
        .satisfies(e -> assertThat(((ExceptionMetier) e).getCode()).isEqualTo(code));
  }
}
