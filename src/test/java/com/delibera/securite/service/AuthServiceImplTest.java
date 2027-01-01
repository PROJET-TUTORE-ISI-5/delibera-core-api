package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.chiffrement.ChiffrementProprietes;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.domaine.EtapeConnexion;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class AuthServiceImplTest {

  private static final String MOT_DE_PASSE = "Kilimandj4";
  private static final Long ECOLE = 7L;

  private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-12-05T09:00:00Z"));
  private final BCryptPasswordEncoder encodeur = new BCryptPasswordEncoder(4);
  private final ChiffrementAes chiffrement = new ChiffrementAes(new ChiffrementProprietes(
      Base64.getEncoder().encodeToString("cle-aes-256-reservee-aux-tests!!".getBytes())));
  private final List<JetonUtilisateur> jetonsEnBase = new ArrayList<>();
  private final List<SessionUtilisateur> sessionsEnBase = new ArrayList<>();

  private UtilisateurRepository utilisateurs;
  private EcoleService ecoles;
  private AuditService audit;
  private NotificationService notifications;
  private EmissionLienActivation liensActivation;
  private AuthServiceImpl service;
  private EmetteurJetonAcces emetteur;
  private Utilisateur paul;
  private boolean doubleAuthentification;

  @BeforeEach
  void preparer() {
    utilisateurs = mock(UtilisateurRepository.class);
    ecoles = mock(EcoleService.class);
    audit = mock(AuditService.class);
    notifications = mock(NotificationService.class);
    liensActivation = mock(EmissionLienActivation.class);
    emetteur = mock(EmetteurJetonAcces.class);
    when(emetteur.emettre(any(), any(), any()))
        .thenReturn(new EmetteurJetonAcces.JetonAcces("jwt", 900));
    when(ecoles.estActive(ECOLE)).thenReturn(true);
    when(ecoles.infos(ECOLE)).thenAnswer(i -> Optional.of(new InfosEcole(ECOLE,
        "Saint Jean Ingénieur", "SJI", "Africa/Douala", true, doubleAuthentification)));

    paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", ECOLE);
    ReflectionTestUtils.setField(paul, "id", 1L);
    paul.changerMotDePasse(encodeur.encode(MOT_DE_PASSE), maintenant());
    when(utilisateurs.findByEmail("paul@sji.cm")).thenReturn(Optional.of(paul));

    service = new AuthServiceImpl(utilisateurs, jetonsEnMemoire(), sessionsEnMemoire(), ecoles,
        encodeur, new PolitiqueMotDePasse(ProprietesDeTest.SECURITE, encodeur), chiffrement,
        emetteur, audit, notifications, liensActivation, ProprietesDeTest.SECURITE, horloge);
  }

  // --- Console de la plateforme (décision 0054) ---

  @AfterEach
  void oublierRequete() {
    RequestContextHolder.resetRequestAttributes();
  }

  private void avecConsole() {
    SecuriteProprietes proprietes = ProprietesDeTest.avecConsole("https://admin.delibera.space/");
    service = new AuthServiceImpl(utilisateurs, jetonsEnMemoire(), sessionsEnMemoire(), ecoles,
        encodeur, new PolitiqueMotDePasse(proprietes, encodeur), chiffrement, emetteur, audit,
        notifications, liensActivation, proprietes, horloge);
  }

  private static void depuis(String origine) {
    MockHttpServletRequest requete = new MockHttpServletRequest();
    if (origine != null) {
      requete.addHeader("Origin", origine);
    }
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
  }

  private Utilisateur adminPlateforme() {
    Utilisateur admin = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    ReflectionTestUtils.setField(admin, "id", 2L);
    admin.changerMotDePasse(encodeur.encode(MOT_DE_PASSE), maintenant());
    when(utilisateurs.findByEmail("admin@delibera.cm")).thenReturn(Optional.of(admin));
    return admin;
  }

  @Test
  void unCompteDeLaPlateformeNeSeConnecteSurLeWebQueDepuisLaConsole() {
    avecConsole();
    adminPlateforme();

    for (String ailleurs : new String[] {null, "https://delibera.space", "https://sji.delibera.space"}) {
      depuis(ailleurs);
      assertCode(() -> service.connecter("admin@delibera.cm", MOT_DE_PASSE, null),
          "CONSOLE_REQUISE");
    }
    depuis("https://ADMIN.delibera.space");
    ResultatConnexion code = service.connecter("admin@delibera.cm", MOT_DE_PASSE, null);
    assertThat(service.verifierCode(code.jetonEtape(), dernierCodeEmail()).estOuverte()).isTrue();
  }

  @Test
  void laConsoleNAccepteQueLesComptesDeLaPlateforme() {
    avecConsole();
    depuis("https://admin.delibera.space");
    assertCode(() -> service.connecter("paul@sji.cm", MOT_DE_PASSE, null), "CONSOLE_RESERVEE");

    depuis("https://sji.delibera.space");
    assertThat(service.connecter("paul@sji.cm", MOT_DE_PASSE, null).etape())
        .isEqualTo(EtapeConnexion.CODE_EMAIL);
  }

  @Test
  void leRefusVientApresLeMotDePasseEtLeMobileNEstPasConcerne() {
    avecConsole();
    adminPlateforme();
    depuis(null);
    assertCode(() -> service.connecter("admin@delibera.cm", "mauvais", null),
        "IDENTIFIANTS_INVALIDES");

    ResultatConnexion code = service.connecter("admin@delibera.cm", MOT_DE_PASSE, null,
        CanalSession.MOBILE);
    assertThat(service.verifierCode(code.jetonEtape(), dernierCodeEmail(), CanalSession.MOBILE)
        .estOuverte()).isTrue();
  }

  @Test
  void uneSessionDeLaPlateformeNeSeRenouvelleQueDepuisLaConsole() {
    avecConsole();
    adminPlateforme();
    depuis("https://admin.delibera.space");
    ResultatConnexion code = service.connecter("admin@delibera.cm", MOT_DE_PASSE, null);
    JetonsSession premiers = service.verifierCode(code.jetonEtape(), dernierCodeEmail()).session();

    depuis("https://delibera.space");
    assertCode(() -> service.renouveler(premiers.jetonRenouvellement()), "CONSOLE_REQUISE");
    depuis("https://admin.delibera.space");
    assertThat(service.renouveler(premiers.jetonRenouvellement()).jetonAcces()).isEqualTo("jwt");
  }

  @Test
  void sansConsoleConfigureeRienNeChange() {
    adminPlateforme();
    depuis("https://sji.delibera.space");
    assertThat(service.connecter("admin@delibera.cm", MOT_DE_PASSE, null).etape())
        .isEqualTo(EtapeConnexion.CODE_EMAIL);
  }

  // --- Connexion simple ---

  @Test
  void leCodeEmailOuvreLaSessionEtRemetLeCompteurAZero() {
    paul.enregistrerEchec(5, Duration.ofMinutes(15), maintenant());

    ResultatConnexion etape = service.connecter(" Paul@SJI.cm ", MOT_DE_PASSE, "41.202.1.1");
    assertThat(etape.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    assertThat(paul.getNbEchecs()).as("seul un code valide remet à zéro").isEqualTo(1);
    ResultatConnexion resultat = service.verifierCode(etape.jetonEtape(), dernierCodeEmail());

    assertThat(resultat.estOuverte()).isTrue();
    assertThat(resultat.session().jetonAcces()).isEqualTo("jwt");
    assertThat(resultat.session().dureeCookie()).isEqualTo(Duration.ofHours(12));
    assertThat(resultat.identite().sigleEcole()).isEqualTo("SJI");
    assertThat(paul.getNbEchecs()).isZero();
    assertThat(paul.getDerniereConnexion()).isEqualTo(maintenant());
    // L'adresse IP vient de la requête du code (ContexteRequete), absente hors du web.
    assertThat(sessionsEnBase).singleElement().satisfies(s -> {
      assertThat(s.getCanal()).isEqualTo(CanalSession.WEB);
      assertThat(s.getEmpreinteJetonRenouvellement())
          .isEqualTo(JetonsAleatoires.empreinte(resultat.session().jetonRenouvellement()));
    });
    verifierJournal("CONNEXION_REUSSIE");
  }

  @Test
  void uneSessionOuverteParLApplicationMobilePorteLeCanalMobile() {
    // Étant donné une connexion depuis l'application mobile (décision 0008)
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, "41.202.1.1",
        CanalSession.MOBILE);
    ResultatConnexion resultat =
        service.verifierCode(etape.jetonEtape(), dernierCodeEmail(), CanalSession.MOBILE);

    // Alors la session porte le canal MOBILE et le journal le précise
    assertThat(resultat.estOuverte()).isTrue();
    assertThat(sessionsEnBase).singleElement()
        .satisfies(s -> assertThat(s.getCanal()).isEqualTo(CanalSession.MOBILE));
    verify(audit).journaliserPour(eq(1L), eq("CONNEXION_REUSSIE"), eq("Utilisateur"), eq(1L),
        eq("Canal : MOBILE"));
  }

  @Test
  void uneConnexionEchoueeNAPasDAuteurMaisVisePourtantLeCompte() {
    // Étant donné un mot de passe incorrect : rien ne prouve qui a fait la tentative
    assertThatThrownBy(() -> service.connecter("paul@sji.cm", "mauvais", "41.202.1.1"))
        .isInstanceOf(ExceptionMetier.class);

    // Alors l'entrée vise le compte, sans auteur
    verify(audit).journaliserPour(org.mockito.ArgumentMatchers.isNull(), eq("CONNEXION_ECHOUEE"),
        eq("Utilisateur"), eq(1L), eq("Mot de passe incorrect"));
  }

  @Test
  void adresseInconnueCompteNonActiveEtMotDePasseFauxRecoiventLaMemeReponse() {
    Utilisateur nouveau = new Utilisateur("nouveau@sji.cm", "Néo", "Phyte", ECOLE);
    when(utilisateurs.findByEmail("nouveau@sji.cm")).thenReturn(Optional.of(nouveau));

    assertCode(() -> service.connecter("inconnu@sji.cm", MOT_DE_PASSE, null),
        "IDENTIFIANTS_INVALIDES");
    assertCode(() -> service.connecter("pas-une-adresse", MOT_DE_PASSE, null),
        "IDENTIFIANTS_INVALIDES");
    assertCode(() -> service.connecter("nouveau@sji.cm", MOT_DE_PASSE, null),
        "IDENTIFIANTS_INVALIDES");
    assertCode(() -> service.connecter("paul@sji.cm", "Mauvais2026", null),
        "IDENTIFIANTS_INVALIDES");
    assertThat(paul.getNbEchecs()).isEqualTo(1);
  }

  @Test
  void leCinquiemeEchecVerrouilleEtPrevientLeTitulaireUneSeuleFois() {
    for (int i = 0; i < 5; i++) {
      assertCode(() -> service.connecter("paul@sji.cm", "Mauvais2026", null),
          "IDENTIFIANTS_INVALIDES");
    }

    assertThat(paul.estVerrouille(maintenant())).isTrue();
    verify(notifications, times(1)).envoyer(argThat(d ->
        d.type() == TypeCourriel.COMPTE_VERROUILLE
            && d.variables().get("heureFin").equals("10 h 15")
            && d.variables().get("lienMotDePasseOublie")
                .equals("http://localhost:5173/app/mot-de-passe-oublie")));
    // Verrouillage journalisé par CompteurEchecs, sans auteur : conséquence des tentatives.
    verify(audit).journaliser(eq("COMPTE_VERROUILLE"), eq("Utilisateur"), eq(1L), any(), any(),
        any(), any(), any());

    // Pendant le verrouillage, même le bon mot de passe reçoit la réponse neutre, sans compter.
    assertCode(() -> service.connecter("paul@sji.cm", MOT_DE_PASSE, null),
        "IDENTIFIANTS_INVALIDES");
    assertThat(paul.getNbEchecs()).isEqualTo(5);
    verify(notifications, times(1)).envoyer(any());

    horloge.avancer(Duration.ofMinutes(15));
    assertThat(service.connecter("paul@sji.cm", MOT_DE_PASSE, null).etape())
        .isEqualTo(EtapeConnexion.CODE_EMAIL);
  }

  // --- Plusieurs écoles (décision 0044) ---

  private static final Long AUTRE = 8L;

  private void rattacherAAutreEcole(boolean doubleAuthentificationAutre) {
    when(ecoles.estActive(AUTRE)).thenReturn(true);
    when(ecoles.infos(AUTRE)).thenReturn(Optional.of(new InfosEcole(AUTRE,
        "Institut Polytechnique", "IP", "Africa/Douala", true, doubleAuthentificationAutre)));
    paul.inviter(AUTRE, maintenant());
    paul.accepterInvitation(AUTRE, maintenant());
  }

  private SessionUtilisateur connecterJusquALaSession() {
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    assertThat(service.verifierCode(etape.jetonEtape(), dernierCodeEmail()).estOuverte())
        .isTrue();
    return sessionsEnBase.get(sessionsEnBase.size() - 1);
  }

  @Test
  void laSessionSOuvreSurLaDerniereEcoleUtilisee() {
    rattacherAAutreEcole(false);
    paul.choisirEcole(AUTRE);

    assertThat(connecterJusquALaSession().getEcoleId()).isEqualTo(AUTRE);
  }

  @Test
  void uneDerniereEcoleInaccessibleCedeLaPlaceALaPremiereParNom() {
    // Étant donné la dernière école (8) suspendue : il reste SJI
    rattacherAAutreEcole(false);
    paul.choisirEcole(AUTRE);
    when(ecoles.estActive(AUTRE)).thenReturn(false);

    assertThat(connecterJusquALaSession().getEcoleId()).isEqualTo(ECOLE);
    assertThat(paul.getDerniereEcoleId()).isEqualTo(ECOLE);
  }

  @Test
  void laDoubleAuthentificationEstExigeeSiUneDesEcolesLExige() {
    rattacherAAutreEcole(true);

    assertThat(service.etapeSuivante(paul, EtapeConnexion.CODE_EMAIL))
        .isEqualTo(EtapeConnexion.ENROLEMENT_TOTP);
  }

  @Test
  void sansEcoleAccessibleLeCompteEstRefuseCommeDesactive() {
    // Étant donné Paul invité ailleurs mais désactivé dans SJI
    when(ecoles.estActive(AUTRE)).thenReturn(true);
    paul.inviter(AUTRE, maintenant());
    paul.desactiverDans(ECOLE);

    assertCode(() -> service.connecter("paul@sji.cm", MOT_DE_PASSE, null), "COMPTE_DESACTIVE");
  }

  @Test
  void compteDesactiveOuEcoleSuspendueNeSontDitsQuApresLeMotDePasse() {
    when(ecoles.estActive(ECOLE)).thenReturn(false);

    assertCode(() -> service.connecter("paul@sji.cm", "Mauvais2026", null),
        "IDENTIFIANTS_INVALIDES");
    assertCode(() -> service.connecter("paul@sji.cm", MOT_DE_PASSE, null), "ECOLE_SUSPENDUE");

    when(ecoles.estActive(ECOLE)).thenReturn(true);
    paul.desactiver();
    assertCode(() -> service.connecter("paul@sji.cm", MOT_DE_PASSE, null), "COMPTE_DESACTIVE");
    assertThat(sessionsEnBase).isEmpty();
  }

  // --- Double authentification ---

  @Test
  void avecLaDoubleAuthentificationPasDeSessionSansCodeValide() {
    String secret = enregistrerApplication();

    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    assertThat(etape.estOuverte()).isFalse();
    assertThat(etape.etape()).isEqualTo(EtapeConnexion.CODE_TOTP);
    assertThat(etape.jetonEtapeExpireDans()).isEqualTo(300);
    assertThat(etape.tentativesRestantes()).isEqualTo(5);
    assertThat(sessionsEnBase).isEmpty();

    assertThatThrownBy(() -> service.verifierCode(etape.jetonEtape(), "000000"))
        .satisfies(e -> {
          assertThat(((ExceptionMetier) e).getCode()).isEqualTo("CODE_INVALIDE");
          assertThat(((ExceptionMetier) e).getProprietes()).containsEntry("tentativesRestantes", 4);
        });

    ResultatConnexion ouverte = service.verifierCode(etape.jetonEtape(), codeDe(secret));
    assertThat(ouverte.estOuverte()).isTrue();
    assertThat(paul.getNbEchecs()).isZero();

    // Le jeton d'étape est consommé.
    assertCode(() -> service.verifierCode(etape.jetonEtape(), codeDe(secret)),
        "JETON_ETAPE_INVALIDE");
  }

  @Test
  void unMotDePasseFauxPuisQuatreCodesFauxVerrouillentEtRevoquentLeJetonDEtape() {
    String secret = enregistrerApplication();
    assertCode(() -> service.connecter("paul@sji.cm", "Mauvais2026", null),
        "IDENTIFIANTS_INVALIDES");

    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    assertThat(paul.getNbEchecs()).as("un mot de passe juste ne remet pas à zéro").isEqualTo(1);
    for (int i = 0; i < 3; i++) {
      assertCode(() -> service.verifierCode(etape.jetonEtape(), "000000"), "CODE_INVALIDE");
    }
    assertCode(() -> service.verifierCode(etape.jetonEtape(), "000000"), "COMPTE_VERROUILLE");

    assertThat(paul.estVerrouille(maintenant())).isTrue();
    assertCode(() -> service.verifierCode(etape.jetonEtape(), codeDe(secret)),
        "JETON_ETAPE_INVALIDE");
  }

  @Test
  void leCodeTotpPasseAvantLeChangementDeMotDePasse() {
    String secret = enregistrerApplication();
    paul.imposerChangementMotDePasse();

    ResultatConnexion code = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    assertThat(code.etape()).isEqualTo(EtapeConnexion.CODE_TOTP);
    assertCode(() -> service.changerMotDePasseInitial(code.jetonEtape(), "Nouveau2026x"),
        "JETON_ETAPE_INVALIDE");

    ResultatConnexion changement = service.verifierCode(code.jetonEtape(), codeDe(secret));
    assertThat(changement.etape()).isEqualTo(EtapeConnexion.CHANGEMENT_MOT_DE_PASSE);

    assertThatThrownBy(() -> service.changerMotDePasseInitial(changement.jetonEtape(), "court"))
        .isInstanceOf(MotDePasseNonConformeException.class);
    ResultatConnexion ouverte =
        service.changerMotDePasseInitial(changement.jetonEtape(), "Nouveau2026x");

    assertThat(ouverte.estOuverte()).isTrue();
    assertThat(encodeur.matches("Nouveau2026x", paul.getMotDePasseHache())).isTrue();
    assertThat(paul.isDoitChangerMotDePasse()).isFalse();
    verifierJournal("MOT_DE_PASSE_CHANGE");
  }

  @Test
  void lEnrolementNOuvreLaSessionQuApresLeCodeDeLaNouvelleApplication() {
    doubleAuthentification = true;

    // L'école exige une application : le code e-mail d'abord, puis l'enregistrement.
    ResultatConnexion code = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    assertThat(code.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    ResultatConnexion etape = service.verifierCode(code.jetonEtape(), dernierCodeEmail());
    assertThat(etape.etape()).isEqualTo(EtapeConnexion.ENROLEMENT_TOTP);
    assertCode(() -> service.confirmerEnrolement(etape.jetonEtape(), "000000"),
        "ENROLEMENT_NON_DEMARRE");

    EnrolementTotp enrolement = service.demarrerEnrolement(etape.jetonEtape());
    assertThat(enrolement.uri()).startsWith("otpauth://totp/").contains(enrolement.secret());
    assertThat(paul.aSecretTotp()).isFalse();
    assertCode(() -> service.confirmerEnrolement(etape.jetonEtape(), "000000"), "CODE_INVALIDE");
    assertThat(sessionsEnBase).isEmpty();

    ResultatConnexion ouverte =
        service.confirmerEnrolement(etape.jetonEtape(), codeDe(enrolement.secret()));

    assertThat(ouverte.estOuverte()).isTrue();
    assertThat(chiffrement.dechiffrer(paul.getSecretTotpChiffre()))
        .isEqualTo(enrolement.secret());
  }

  @Test
  void uneNouvelleConnexionAnnuleLeJetonDEtapePrecedent() {
    enregistrerApplication();
    ResultatConnexion premiere = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    service.connecter("paul@sji.cm", MOT_DE_PASSE, null);

    assertCode(() -> service.verifierCode(premiere.jetonEtape(), "000000"),
        "JETON_ETAPE_INVALIDE");
  }

  @Test
  void unJetonDEtapeExpireApresCinqMinutes() {
    enregistrerApplication();
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);

    horloge.avancer(Duration.ofMinutes(5));

    assertCode(() -> service.verifierCode(etape.jetonEtape(), "000000"), "JETON_ETAPE_INVALIDE");
    assertCode(() -> service.verifierCode(null, "000000"), "JETON_ETAPE_INVALIDE");
  }

  @Test
  void lAdministrateurDeLaPlateformeRecoitLeCodeEmailSansEtreObligeDEnregistrerUneApplication() {
    Utilisateur admin = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    ReflectionTestUtils.setField(admin, "id", 2L);
    admin.changerMotDePasse(encodeur.encode(MOT_DE_PASSE), maintenant());
    when(utilisateurs.findByEmail("admin@delibera.cm")).thenReturn(Optional.of(admin));
    doubleAuthentification = true;

    ResultatConnexion code = service.connecter("admin@delibera.cm", MOT_DE_PASSE, null);
    assertThat(code.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    assertThat(service.verifierCode(code.jetonEtape(), dernierCodeEmail()).estOuverte()).isTrue();
    verify(ecoles, never()).estActive(isNull());

    // Avec une application enregistrée depuis « Mon compte », son code remplace l'e-mail.
    String secret = Totp.nouveauSecret();
    admin.preparerSecretTotp(chiffrement.chiffrer(secret));
    admin.confirmerSecretTotp(maintenant());
    ResultatConnexion totp = service.connecter("admin@delibera.cm", MOT_DE_PASSE, null);
    assertThat(totp.etape()).isEqualTo(EtapeConnexion.CODE_TOTP);
    assertThat(service.verifierCode(totp.jetonEtape(), codeDe(secret)).estOuverte()).isTrue();
  }

  // --- Code par e-mail (décision 0038) ---

  @Test
  void sansApplicationUnCodeDeSixChiffresPartParEmailPourCinqMinutes() {
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);

    assertThat(etape.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    assertThat(etape.jetonEtapeExpireDans()).isEqualTo(300);
    assertThat(etape.tentativesRestantes()).isEqualTo(5);
    verify(notifications).envoyer(argThat(d -> d.type() == TypeCourriel.CODE_CONNEXION
        && d.destinataire().equals("paul@sji.cm")
        && d.variables().get("code").toString().matches("\\d{6}")
        && d.variables().get("heureLimite").equals("10 h 05")));
    assertThat(jetonsEnBase).singleElement().satisfies(j -> {
      assertThat(j.getEmpreinteCode()).isNotBlank().isNotEqualTo(dernierCodeEmail());
      assertThat(j.getCodeEnvoyeLe()).isEqualTo(maintenant());
    });

    assertThatThrownBy(() -> service.verifierCode(etape.jetonEtape(), autreCode()))
        .satisfies(e -> {
          assertThat(((ExceptionMetier) e).getCode()).isEqualTo("CODE_INVALIDE");
          assertThat(((ExceptionMetier) e).getProprietes()).containsEntry("tentativesRestantes", 4);
        });
    verify(audit).journaliserPour(isNull(), eq("CONNEXION_ECHOUEE"), eq("Utilisateur"), eq(1L),
        eq("Code e-mail incorrect"));
    String code = dernierCodeEmail();
    assertThat(service.verifierCode(etape.jetonEtape(), code).estOuverte()).isTrue();
    assertCode(() -> service.verifierCode(etape.jetonEtape(), code), "JETON_ETAPE_INVALIDE");
  }

  @Test
  void leCodeEmailExpireApresCinqMinutes() {
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    horloge.avancer(Duration.ofMinutes(5));

    assertCode(() -> service.verifierCode(etape.jetonEtape(), dernierCodeEmail()),
        "JETON_ETAPE_INVALIDE");
  }

  @Test
  void unNouveauCodeSeDemandeApres45SecondesEtRemplaceLAncien() {
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    String ancien = dernierCodeEmail();
    horloge.avancer(Duration.ofSeconds(30));

    assertThatThrownBy(() -> service.renvoyerCode(etape.jetonEtape())).satisfies(e -> {
      assertThat(((ExceptionMetier) e).getCode()).isEqualTo("RENVOI_TROP_TOT");
      assertThat(((ExceptionMetier) e).getProprietes()).containsEntry("secondesRestantes", 15L);
    });

    horloge.avancer(Duration.ofSeconds(15));
    ResultatConnexion nouvelle = service.renvoyerCode(etape.jetonEtape());

    assertThat(nouvelle.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    assertThat(nouvelle.jetonEtape()).isNotEqualTo(etape.jetonEtape());
    verify(notifications, times(2)).envoyer(argThat(d -> d.type() == TypeCourriel.CODE_CONNEXION));
    assertCode(() -> service.verifierCode(etape.jetonEtape(), ancien), "JETON_ETAPE_INVALIDE");
    assertThat(service.verifierCode(nouvelle.jetonEtape(), dernierCodeEmail()).estOuverte())
        .isTrue();
  }

  @Test
  void cinqCodesEmailFauxVerrouillentLeCompte() {
    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    for (int i = 0; i < 4; i++) {
      assertCode(() -> service.verifierCode(etape.jetonEtape(), autreCode()), "CODE_INVALIDE");
    }
    assertCode(() -> service.verifierCode(etape.jetonEtape(), autreCode()), "COMPTE_VERROUILLE");

    assertThat(paul.estVerrouille(maintenant())).isTrue();
    assertCode(() -> service.verifierCode(etape.jetonEtape(), dernierCodeEmail()),
        "JETON_ETAPE_INVALIDE");
  }

  @Test
  void avecUneApplicationLeCodeTotpRemplaceLEmailMemeSiLEcoleNeLExigePas() {
    String secret = enregistrerApplication();
    doubleAuthentification = false;

    ResultatConnexion etape = service.connecter("paul@sji.cm", MOT_DE_PASSE, null);

    assertThat(etape.etape()).isEqualTo(EtapeConnexion.CODE_TOTP);
    assertCode(() -> service.renvoyerCode(etape.jetonEtape()), "JETON_ETAPE_INVALIDE");
    verify(notifications, never()).envoyer(any());
    assertThat(service.verifierCode(etape.jetonEtape(), codeDe(secret)).estOuverte()).isTrue();
  }

  // --- Activation ---

  @Test
  void lActivationDefinitLeMotDePasseEtOuvreLaSession() {
    Utilisateur nouveau = nouveauCompte(null);
    String lien = lienActivation(nouveau);

    ResultatConnexion resultat = service.activer(lien, "Nouveau2026x");

    assertThat(resultat.estOuverte()).isTrue();
    assertThat(encodeur.matches("Nouveau2026x", nouveau.getMotDePasseHache())).isTrue();
    verifierJournal("COMPTE_ACTIVE");
    assertCode(() -> service.activer(lien, "Nouveau2026x"), "LIEN_INVALIDE");
  }

  @Test
  void lActivationDansUneEcoleExigeantLaDoubleAuthentificationDemandeLEnrolement() {
    doubleAuthentification = true;
    Utilisateur nouveau = nouveauCompte(ECOLE);

    ResultatConnexion resultat = service.activer(lienActivation(nouveau), "Nouveau2026x");

    assertThat(resultat.etape()).isEqualTo(EtapeConnexion.ENROLEMENT_TOTP);
    assertThat(sessionsEnBase).isEmpty();
  }

  @Test
  void unMotDePasseNonConformeLaisseLeLienValable() {
    Utilisateur nouveau = nouveauCompte(null);
    String lien = lienActivation(nouveau);

    assertThatThrownBy(() -> service.activer(lien, "nouveau2026"))
        .isInstanceOf(MotDePasseNonConformeException.class);
    assertThatThrownBy(() -> service.activer(lien, "Neo-Phyte2026"))
        .isInstanceOf(MotDePasseNonConformeException.class);

    assertThat(service.activer(lien, "Kilimandj4").estOuverte()).isTrue();
  }

  @Test
  void unLienExpireInconnuOuDUnCompteDejaActiveEstRefuse() {
    Utilisateur nouveau = nouveauCompte(null);
    String lien = lienActivation(nouveau);
    horloge.avancer(Duration.ofHours(72));

    assertCode(() -> service.activer(lien, "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.activer("inconnu", "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.activer(null, "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.activer(lienActivation(paul), "Nouveau2026x"), "LIEN_INVALIDE");
  }

  @Test
  void unCompteDesactiveNePeutPasEtreActive() {
    Utilisateur nouveau = nouveauCompte(ECOLE);
    nouveau.desactiver();

    assertCode(() -> service.activer(lienActivation(nouveau), "Nouveau2026x"),
        "COMPTE_DESACTIVE");
  }

  private Utilisateur nouveauCompte(Long ecoleId) {
    Utilisateur nouveau = new Utilisateur("neo@sji.cm", "Néo", "Phyte", ecoleId);
    ReflectionTestUtils.setField(nouveau, "id", 3L);
    return nouveau;
  }

  private String lienActivation(Utilisateur utilisateur) {
    String jeton = JetonsAleatoires.nouveau();
    jetonsEnBase.add(new JetonUtilisateur(utilisateur, TypeJeton.ACTIVATION,
        JetonsAleatoires.empreinte(jeton), maintenant().plusHours(72)));
    return jeton;
  }

  // --- Mot de passe oublié (CU18) ---

  @Test
  void laDemandeMetEnFileUnLienDeTrenteMinutesQuiAnnuleLePrecedent() {
    service.demanderReinitialisation(" Paul@SJI.cm ");
    service.demanderReinitialisation("paul@sji.cm");

    List<JetonUtilisateur> liens = jetonsEnBase.stream()
        .filter(j -> j.getType() == TypeJeton.REINITIALISATION).toList();
    assertThat(liens).hasSize(2);
    assertThat(liens.get(0).estValide(maintenant())).isFalse();
    assertThat(liens.get(1).getExpireLe()).isEqualTo(maintenant().plusMinutes(30));
    org.mockito.ArgumentCaptor<DemandeCourriel> courriel =
        org.mockito.ArgumentCaptor.forClass(DemandeCourriel.class);
    verify(notifications, times(2)).envoyer(courriel.capture());
    DemandeCourriel dernier = courriel.getValue();
    assertThat(dernier.type()).isEqualTo(TypeCourriel.REINITIALISATION);
    assertThat(dernier.destinataire()).isEqualTo("paul@sji.cm");
    assertThat(dernier.variables())
        .containsEntry("nomComplet", "Paul Mbida")
        .containsEntry("demandeLe", "5 décembre 2026 à 10 h 00")
        .containsEntry("heureLimite", "10 h 30")
        .containsEntry("nomEcole", "Saint Jean Ingénieur");
    assertThat((String) dernier.variables().get("lien"))
        .startsWith("http://localhost:5173/app/reinitialisation?jeton=");
  }

  @Test
  void uneAdresseInconnueUnCompteDesactiveOuUneEcoleSuspendueNeRecoiventRien() {
    service.demanderReinitialisation("inconnu@sji.cm");
    service.demanderReinitialisation("pas-une-adresse");
    service.demanderReinitialisation(null);
    paul.desactiver();
    service.demanderReinitialisation("paul@sji.cm");
    paul.reactiver();
    when(ecoles.estActive(ECOLE)).thenReturn(false);
    service.demanderReinitialisation("paul@sji.cm");

    assertThat(jetonsEnBase).isEmpty();
    verify(notifications, never()).envoyer(any());
  }

  @Test
  void unCompteNonActiveRecoitUnNouveauLienDActivation() {
    Utilisateur nouveau = nouveauCompte(ECOLE);
    when(utilisateurs.findByEmail("neo@sji.cm")).thenReturn(Optional.of(nouveau));

    service.demanderReinitialisation("neo@sji.cm");

    verify(liensActivation).emettre(nouveau);
    assertThat(jetonsEnBase).isEmpty();
    verify(notifications, never()).envoyer(any());
  }

  @Test
  void laReinitialisationChangeLeMotDePasseEtFermeLesSessions() {
    service.connecter("paul@sji.cm", MOT_DE_PASSE, null);
    String lien = lienReinitialisation();
    String autre = lienReinitialisation();

    service.reinitialiser(lien, "Nouveau2026x");

    assertThat(encodeur.matches("Nouveau2026x", paul.getMotDePasseHache())).isTrue();
    assertThat(sessionsEnBase).allMatch(SessionUtilisateur::isRevoquee);
    verifierJournal("MOT_DE_PASSE_REINITIALISE");
    assertCode(() -> service.reinitialiser(lien, "Encore2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.reinitialiser(autre, "Encore2026x"), "LIEN_INVALIDE");
    assertThat(connecterAvecCodeEmail("paul@sji.cm", "Nouveau2026x").estOuverte()).isTrue();
  }

  @Test
  void unMotDePasseNonConformeOuIdentiqueLaisseLeLienValable() {
    String lien = lienReinitialisation();

    assertThatThrownBy(() -> service.reinitialiser(lien, "nouveau2026"))
        .isInstanceOf(MotDePasseNonConformeException.class);
    assertThatThrownBy(() -> service.reinitialiser(lien, MOT_DE_PASSE))
        .isInstanceOf(MotDePasseNonConformeException.class);

    service.reinitialiser(lien, "Nouveau2026x");
  }

  @Test
  void unLienExpireInconnuOuDActivationEstRefuse() {
    String lien = lienReinitialisation();
    horloge.avancer(Duration.ofMinutes(30));

    assertCode(() -> service.reinitialiser(lien, "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.reinitialiser("inconnu", "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.reinitialiser(null, "Nouveau2026x"), "LIEN_INVALIDE");
    assertCode(() -> service.reinitialiser(lienActivation(paul), "Nouveau2026x"),
        "LIEN_INVALIDE");
    assertThat(encodeur.matches(MOT_DE_PASSE, paul.getMotDePasseHache())).isTrue();
  }

  @Test
  void laReinitialisationNeLevePasLeVerrouillage() {
    for (int i = 0; i < 5; i++) {
      assertCode(() -> service.connecter("paul@sji.cm", "Mauvais2026", null),
          "IDENTIFIANTS_INVALIDES");
    }
    service.demanderReinitialisation("paul@sji.cm");
    String lien = lienReinitialisation();

    service.reinitialiser(lien, "Nouveau2026x");

    assertThat(paul.estVerrouille(maintenant())).isTrue();
    assertCode(() -> service.connecter("paul@sji.cm", "Nouveau2026x", null),
        "IDENTIFIANTS_INVALIDES");
    horloge.avancer(Duration.ofMinutes(15));
    assertThat(connecterAvecCodeEmail("paul@sji.cm", "Nouveau2026x").estOuverte()).isTrue();
  }

  @Test
  void leContexteDuLienDonneLAdresseSansConsommerLeLien() {
    String lien = lienReinitialisation();

    assertThat(service.adresseDuLienDeReinitialisation(lien)).isEqualTo("paul@sji.cm");
    assertThat(service.adresseDuLienDeReinitialisation(lien)).isEqualTo("paul@sji.cm");

    service.reinitialiser(lien, "Nouveau2026x");
    assertCode(() -> service.adresseDuLienDeReinitialisation(lien), "LIEN_INVALIDE");
  }

  @Test
  void leContexteDUnLienExpireInconnuOuDActivationEstRefuse() {
    String lien = lienReinitialisation();
    String activation = lienActivation(paul);

    assertCode(() -> service.adresseDuLienDeReinitialisation(null), "LIEN_INVALIDE");
    assertCode(() -> service.adresseDuLienDeReinitialisation("inconnu"), "LIEN_INVALIDE");
    assertCode(() -> service.adresseDuLienDeReinitialisation(activation), "LIEN_INVALIDE");
    horloge.avancer(Duration.ofMinutes(30));
    assertCode(() -> service.adresseDuLienDeReinitialisation(lien), "LIEN_INVALIDE");
  }

  @Test
  void leContexteDUnCompteDesactiveEstRefuse() {
    String lien = lienReinitialisation();
    paul.desactiver();

    assertCode(() -> service.adresseDuLienDeReinitialisation(lien), "COMPTE_DESACTIVE");
  }

  @Test
  void unCompteDesactiveNePeutPasReinitialiser() {
    String lien = lienReinitialisation();
    paul.desactiver();

    assertCode(() -> service.reinitialiser(lien, "Nouveau2026x"), "COMPTE_DESACTIVE");
  }

  private String lienReinitialisation() {
    String jeton = JetonsAleatoires.nouveau();
    jetonsEnBase.add(new JetonUtilisateur(paul, TypeJeton.REINITIALISATION,
        JetonsAleatoires.empreinte(jeton), maintenant().plusMinutes(30)));
    return jeton;
  }

  // --- Renouvellement ---

  @Test
  void leRenouvellementFaitTournerLeJeton() {
    JetonsSession premiers = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    horloge.avancer(Duration.ofMinutes(10));

    JetonsSession seconds = service.renouveler(premiers.jetonRenouvellement());

    assertThat(seconds.jetonRenouvellement()).isNotEqualTo(premiers.jetonRenouvellement());
    assertThat(seconds.dureeCookie()).isEqualTo(Duration.ofHours(12).minusMinutes(10));
    SessionUtilisateur session = sessionsEnBase.getFirst();
    assertThat(session.getEmpreinteJetonPrecedent())
        .isEqualTo(JetonsAleatoires.empreinte(premiers.jetonRenouvellement()));
  }

  @Test
  void leJetonPrecedentDansLesDixSecondesEstUnRenouvellementConcurrent() {
    JetonsSession premiers = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    service.renouveler(premiers.jetonRenouvellement());
    horloge.avancer(Duration.ofSeconds(9));

    assertCode(() -> service.renouveler(premiers.jetonRenouvellement()),
        "RENOUVELLEMENT_CONCURRENT");
    assertThat(sessionsEnBase.getFirst().isRevoquee()).isFalse();
  }

  @Test
  void leJetonPrecedentApresDixSecondesRevoqueLaSession() {
    JetonsSession premiers = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    JetonsSession seconds = service.renouveler(premiers.jetonRenouvellement());
    horloge.avancer(Duration.ofSeconds(11));

    assertCode(() -> service.renouveler(premiers.jetonRenouvellement()), "SESSION_REVOQUEE");

    assertThat(sessionsEnBase.getFirst().isRevoquee()).isTrue();
    verifierJournal("REEMPLOI_JETON_RENOUVELLEMENT");
    assertCode(() -> service.renouveler(seconds.jetonRenouvellement()), "SESSION_REVOQUEE");
  }

  @Test
  void uneSessionInactiveOuTropAncienneExpire() {
    JetonsSession jetons = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    horloge.avancer(Duration.ofMinutes(31));
    assertCode(() -> service.renouveler(jetons.jetonRenouvellement()), "SESSION_EXPIREE");

    JetonsSession autres = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    String jeton = autres.jetonRenouvellement();
    // 24 renouvellements toutes les 29 min : 11 h 36, la session reste active.
    for (int i = 0; i < 24; i++) {
      horloge.avancer(Duration.ofMinutes(29));
      jeton = service.renouveler(jeton).jetonRenouvellement();
    }
    String dernier = jeton;
    horloge.avancer(Duration.ofMinutes(29));
    assertCode(() -> service.renouveler(dernier), "SESSION_EXPIREE");
    assertCode(() -> service.renouveler(null), "SESSION_EXPIREE");
  }

  @Test
  void laDesactivationDuCompteRevoqueLaSessionAuRenouvellement() {
    JetonsSession jetons = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();
    paul.desactiver();

    assertCode(() -> service.renouveler(jetons.jetonRenouvellement()), "SESSION_REVOQUEE");
    assertThat(sessionsEnBase.getFirst().isRevoquee()).isTrue();
  }

  @Test
  void laDeconnexionRevoqueLaSession() {
    JetonsSession jetons = connecterAvecCodeEmail("paul@sji.cm", MOT_DE_PASSE).session();

    service.deconnecterParJeton(jetons.jetonRenouvellement());
    service.deconnecterParJeton("inconnu");

    assertThat(sessionsEnBase.getFirst().isRevoquee()).isTrue();
    verifierJournal("DECONNEXION");
    assertCode(() -> service.renouveler(jetons.jetonRenouvellement()), "SESSION_REVOQUEE");
  }

  // --- Outils ---

  /** Connexion d'un compte sans application : mot de passe, puis code reçu par e-mail. */
  private ResultatConnexion connecterAvecCodeEmail(String email, String motDePasse) {
    ResultatConnexion etape = service.connecter(email, motDePasse, null);
    assertThat(etape.etape()).isEqualTo(EtapeConnexion.CODE_EMAIL);
    return service.verifierCode(etape.jetonEtape(), dernierCodeEmail());
  }

  /** Code du dernier courriel « Code de connexion » demandé. */
  private String dernierCodeEmail() {
    ArgumentCaptor<DemandeCourriel> demandes = ArgumentCaptor.forClass(DemandeCourriel.class);
    verify(notifications, org.mockito.Mockito.atLeastOnce()).envoyer(demandes.capture());
    return demandes.getAllValues().reversed().stream()
        .filter(d -> d.type() == TypeCourriel.CODE_CONNEXION)
        .findFirst().orElseThrow().variables().get("code").toString();
  }

  /** Un code de 6 chiffres différent du dernier envoyé. */
  private String autreCode() {
    return String.format("%06d", (Integer.parseInt(dernierCodeEmail()) + 1) % 1_000_000);
  }

  private String enregistrerApplication() {
    doubleAuthentification = true;
    String secret = Totp.nouveauSecret();
    paul.preparerSecretTotp(chiffrement.chiffrer(secret));
    paul.confirmerSecretTotp(maintenant());
    return secret;
  }

  private String codeDe(String secret) {
    return Totp.code(secret, horloge.instant());
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.ofInstant(horloge.instant(), ZoneOffset.UTC);
  }

  private void verifierJournal(String action) {
    verify(audit, org.mockito.Mockito.atLeastOnce()).journaliserPour(any(), eq(action),
        eq("Utilisateur"), any(), any());
  }

  private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable appel,
      String code) {
    assertThatThrownBy(appel)
        .isInstanceOf(ExceptionMetier.class)
        .satisfies(e -> assertThat(((ExceptionMetier) e).getCode()).isEqualTo(code));
  }

  private JetonUtilisateurRepository jetonsEnMemoire() {
    JetonUtilisateurRepository depot = mock(JetonUtilisateurRepository.class);
    when(depot.save(any())).thenAnswer(i -> {
      jetonsEnBase.add(i.getArgument(0));
      return i.getArgument(0);
    });
    when(depot.findByEmpreinteAndType(any(), any())).thenAnswer(i -> jetonsEnBase.stream()
        .filter(j -> j.getEmpreinte().equals(i.getArgument(0))
            && j.getType() == i.getArgument(1))
        .findFirst());
    when(depot.findByUtilisateurIdAndTypeAndUtiliseFalse(anyLong(), any())).thenAnswer(i ->
        jetonsEnBase.stream()
            .filter(j -> j.getUtilisateur().getId().equals(i.getArgument(0))
                && j.getType() == i.<TypeJeton>getArgument(1) && !j.isUtilise())
            .toList());
    return depot;
  }

  private SessionUtilisateurRepository sessionsEnMemoire() {
    SessionUtilisateurRepository depot = mock(SessionUtilisateurRepository.class);
    when(depot.save(any())).thenAnswer(i -> {
      SessionUtilisateur session = i.getArgument(0);
      ReflectionTestUtils.setField(session, "id", (long) sessionsEnBase.size() + 1);
      sessionsEnBase.add(session);
      return session;
    });
    when(depot.findById(any())).thenAnswer(i -> sessionsEnBase.stream()
        .filter(s -> s.getId().equals(i.getArgument(0))).findFirst());
    when(depot.findByEmpreinteJetonRenouvellement(any())).thenAnswer(i -> sessionsEnBase.stream()
        .filter(s -> s.getEmpreinteJetonRenouvellement().equals(i.getArgument(0))).findFirst());
    when(depot.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(any()))
        .thenAnswer(i -> sessionsEnBase.stream()
            .filter(s -> s.getUtilisateur().getId().equals(i.getArgument(0))
                && !s.isRevoquee())
            .toList());
    when(depot.findByEmpreinteJetonPrecedent(any())).thenAnswer(i -> sessionsEnBase.stream()
        .filter(s -> i.getArgument(0).equals(s.getEmpreinteJetonPrecedent())).findFirst());
    return depot;
  }

  /** Horloge que les tests font avancer. */
  static final class HorlogeReglable extends Clock {

    private Instant instant;

    HorlogeReglable(Instant depart) {
      this.instant = depart;
    }

    void avancer(Duration duree) {
      instant = instant.plus(duree);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return instant;
    }
  }
}
