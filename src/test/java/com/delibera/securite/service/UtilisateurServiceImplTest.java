package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.AffectationRoleRepository;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import com.delibera.securite.service.CompteVue.Fiche;
import com.delibera.securite.service.CompteVue.NouvelleAffectation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** CU12 : comptes de l'école, état, double authentification et affectations. */
class UtilisateurServiceImplTest {

  private static final Long SJI = 7L;
  private static final LocalDate RENTREE = LocalDate.of(2026, 9, 1);
  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 7, 9, 0);

  private final List<Utilisateur> comptesEnBase = new ArrayList<>();
  private final List<SessionUtilisateur> sessionsEnBase = new ArrayList<>();

  private JetonUtilisateurRepository jetons;
  private ReferentielService referentiel;
  private EmissionLienActivation liens;
  private AuditService audit;
  private UtilisateurServiceImpl service;
  private Role gestionnaire;
  private Role plateforme;
  private Utilisateur awa;
  private long prochainId = 100;

  @BeforeEach
  void preparer() {
    ContexteEcole.definir(SJI);
    UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class);
    when(utilisateurs.save(any())).thenAnswer(i -> enregistrer(i.getArgument(0)));
    when(utilisateurs.findByEmail(anyString())).thenAnswer(i -> comptesEnBase.stream()
        .filter(u -> u.getEmail().equals(i.getArgument(0))).findFirst());
    when(utilisateurs.rattacheParId(any(), any())).thenAnswer(i -> comptesEnBase.stream()
        .filter(u -> u.getId().equals(i.getArgument(0))
            && u.rattachement(i.getArgument(1)).isPresent())
        .findFirst());

    RoleRepository roles = mock(RoleRepository.class);
    gestionnaire = role(3L, "GESTIONNAIRE_ACADEMIQUE", "Gestionnaire académique", false);
    plateforme = role(1L, "ADMIN_PLATEFORME", "Administrateur de la plateforme", true);
    when(roles.visibleParId(any(), any())).thenAnswer(i -> Optional.ofNullable(
        i.getArgument(0).equals(3L) ? gestionnaire
            : i.getArgument(0).equals(1L) ? plateforme : null));

    AffectationRoleRepository affectations = mock(AffectationRoleRepository.class);
    when(affectations.save(any())).thenAnswer(i -> {
      Object affectation = i.getArgument(0);
      ReflectionTestUtils.setField(affectation, "id", prochainId++);
      return affectation;
    });
    SessionUtilisateurRepository sessions = mock(SessionUtilisateurRepository.class);
    when(sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(any()))
        .thenAnswer(i -> sessionsEnBase.stream()
            .filter(s -> s.getUtilisateur().getId().equals(i.getArgument(0))
                && !s.isRevoquee())
            .toList());
    jetons = mock(JetonUtilisateurRepository.class);
    EcoleService ecoles = mock(EcoleService.class);
    when(ecoles.infos(SJI)).thenReturn(Optional.of(new InfosEcole(SJI, "École d'exemple",
        "EDE", "Africa/Douala", true, true)));
    referentiel = mock(ReferentielService.class);
    liens = mock(EmissionLienActivation.class);
    audit = mock(AuditService.class);

    service = new UtilisateurServiceImpl(new UtilisateurServiceImpl.Depots(utilisateurs, roles,
        affectations, sessions, jetons), mock(AppartenanceJury.class), ecoles, referentiel,
        liens, mock(EmissionInvitation.class), audit,
        ProprietesDeTest.SECURITE, new AuthServiceImplTest.HorlogeReglable(
            Instant.parse("2026-12-07T09:00:00Z")));

    awa = enregistrer(new Utilisateur("a.ndongo@ecole.test", "Awa", "Ndongo", SJI));
    awa.changerMotDePasse("empreinte", T0.minusDays(30));
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  // --- Création ---

  @Test
  void creerUnCompteLAffecteEtEnvoieLeLienDActivation() {
    // Quand
    Fiche fiche = service.creer(" P.Mbida@Ecole.test ", "Paul", "Mbida", List.of(
        new NouvelleAffectation(3L, TypePerimetre.ECOLE, null, RENTREE, null)));

    // Alors
    assertThat(fiche.email()).isEqualTo("p.mbida@ecole.test");
    assertThat(fiche.statut()).isEqualTo(StatutCompte.EN_ATTENTE_ACTIVATION);
    assertThat(fiche.affectations()).singleElement()
        .satisfies(a -> {
          assertThat(a.roleCode()).isEqualTo("GESTIONNAIRE_ACADEMIQUE");
          assertThat(a.perimetreLibelle()).isEqualTo("École d'exemple");
          assertThat(a.valide()).isTrue();
        });
    assertThat(fiche.doubleAuthentificationExigee()).isTrue();
    verify(liens).emettre(any(Utilisateur.class));
    verify(audit).journaliser(eq("COMPTE_CREE"), eq("Utilisateur"), eq(fiche.id()), isNull(),
        isNull(), isNull(), isNull(), any());
    verify(audit).journaliser(eq("ROLE_AFFECTE"), eq("Utilisateur"), eq(fiche.id()), isNull(),
        anyString(), isNull(), isNull(), any());
  }

  @Test
  void uneAdresseDejaPriseEstRefuseeSansTenirCompteDeLaCasse() {
    assertThatThrownBy(() -> service.creer("A.NDONGO@ecole.test", "Awa", "Autre", List.of()))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("EMAIL_DEJA_UTILISE"));
    verify(liens, never()).emettre(any());
  }

  @Test
  void leRoleDeLaPlateformeNeSAttribuePasAUnCompteDEcole() {
    assertThatThrownBy(() -> service.affecterRole(awa.getId(),
        new NouvelleAffectation(1L, TypePerimetre.ECOLE, null, RENTREE, null)))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  @Test
  void unCycleQuiNExistePasDansLEcoleEstRefuse() {
    when(referentiel.cycle(20L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.affecterRole(awa.getId(),
        new NouvelleAffectation(3L, TypePerimetre.CYCLE, 20L, RENTREE, null)))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("PERIMETRE_INTROUVABLE"));
    assertThat(awa.getAffectations()).isEmpty();
  }

  @Test
  void unCompteSansEcoleNeGerePasDeComptes() {
    ContexteEcole.effacer();

    assertThatThrownBy(() -> service.fiche(awa.getId()))
        .isInstanceOf(AccesRefuseException.class);
  }

  @Test
  void unCompteDUneAutreEcoleEstIntrouvable() {
    Utilisateur ailleurs = enregistrer(new Utilisateur("x@autre.test", "X", "Y", 8L));

    assertThatThrownBy(() -> service.fiche(ailleurs.getId()))
        .isInstanceOf(RessourceIntrouvableException.class);
    assertThatThrownBy(() -> service.desactiver(ailleurs.getId()))
        .isInstanceOf(RessourceIntrouvableException.class);
    assertThat(ailleurs.isActif()).isTrue();
  }

  // --- Identité ---

  @Test
  void modifierGardeLesChampsAbsentsEtRefuseUneAdresseDejaPrise() {
    enregistrer(new Utilisateur("pris@ecole.test", "P", "Q", SJI));

    Fiche fiche = service.modifier(awa.getId(), null, "Awa Marie", null);
    assertThat(fiche.prenom()).isEqualTo("Awa Marie");
    assertThat(fiche.nom()).isEqualTo("Ndongo");
    assertThat(fiche.email()).isEqualTo("a.ndongo@ecole.test");

    assertThatThrownBy(() -> service.modifier(awa.getId(), "PRIS@ecole.test", null, null))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("EMAIL_DEJA_UTILISE"));
    // Garder sa propre adresse n'est pas un conflit.
    service.modifier(awa.getId(), "A.Ndongo@ecole.test", null, null);
  }

  // --- État ---

  @Test
  void desactiverFermeLesSessionsEtLesJetonsDEtape() {
    SessionUtilisateur session = session(awa);
    JetonUtilisateur etape = mock(JetonUtilisateur.class);
    when(jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(awa.getId(),
        TypeJeton.ETAPE_CONNEXION)).thenReturn(List.of(etape));

    Fiche fiche = service.desactiver(awa.getId());

    assertThat(fiche.statut()).isEqualTo(StatutCompte.DESACTIVE);
    assertThat(fiche.sessionsOuvertes()).isZero();
    assertThat(session.isRevoquee()).isTrue();
    verify(etape).revoquer();
    verify(audit).journaliser("COMPTE_DESACTIVE", "Utilisateur", awa.getId(), null,
        "1 session(s) fermée(s)", null, null, null);

    assertThat(service.reactiver(awa.getId()).statut()).isEqualTo(StatutCompte.ACTIF);
  }

  @Test
  void deverrouillerExigeUnCompteVerrouille() {
    assertThatThrownBy(() -> service.deverrouiller(awa.getId()))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("COMPTE_NON_VERROUILLE"));

    for (int i = 0; i < 5; i++) {
      awa.enregistrerEchec(5, Duration.ofMinutes(15), T0);
    }
    assertThat(service.fiche(awa.getId()).statut()).isEqualTo(StatutCompte.VERROUILLE);

    Fiche fiche = service.deverrouiller(awa.getId());
    assertThat(fiche.statut()).isEqualTo(StatutCompte.ACTIF);
    assertThat(fiche.nbEchecs()).isZero();
    assertThat(fiche.verrouilleJusqua()).isNull();
  }

  @Test
  void reinitialiserLaDoubleAuthentificationEffaceLeSecretEtFermeLesSessions() {
    awa.preparerSecretTotp("secret-chiffre");
    awa.confirmerSecretTotp(T0.minusDays(10));
    SessionUtilisateur session = session(awa);

    Fiche fiche = service.reinitialiserDoubleAuthentification(awa.getId());

    assertThat(awa.aSecretTotp()).isFalse();
    assertThat(fiche.totpEnregistreLe()).isNull();
    assertThat(session.isRevoquee()).isTrue();
  }

  @Test
  void leLienDActivationNeSeRenvoiePasAUnCompteActive() {
    assertThatThrownBy(() -> service.renvoyerLienActivation(awa.getId()))
        .isInstanceOfSatisfying(ExceptionMetier.class,
            e -> assertThat(e.getCode()).isEqualTo("COMPTE_DEJA_ACTIVE"));

    Utilisateur nouveau = enregistrer(new Utilisateur("n@ecole.test", "N", "M", SJI));
    service.renvoyerLienActivation(nouveau.getId());
    verify(liens).emettre(nouveau);
  }

  // --- Affectations ---

  @Test
  void retirerUneAffectationFermeLesSessions() {
    var affectation = service.affecterRole(awa.getId(),
        new NouvelleAffectation(3L, TypePerimetre.ECOLE, null, RENTREE, null));
    SessionUtilisateur session = session(awa);

    service.retirerAffectation(awa.getId(), affectation.id());

    assertThat(awa.getAffectations()).isEmpty();
    assertThat(session.isRevoquee()).isTrue();
    assertThatThrownBy(() -> service.retirerAffectation(awa.getId(), affectation.id()))
        .isInstanceOf(RessourceIntrouvableException.class);
  }

  // --- Outils ---

  private Utilisateur enregistrer(Utilisateur utilisateur) {
    if (utilisateur.getId() == null) {
      ReflectionTestUtils.setField(utilisateur, "id", prochainId++);
      ReflectionTestUtils.setField(utilisateur, "creeLe", T0.minusDays(60));
      comptesEnBase.add(utilisateur);
    }
    return utilisateur;
  }

  private SessionUtilisateur session(Utilisateur utilisateur) {
    SessionUtilisateur session = new SessionUtilisateur(utilisateur,
        "%064d".formatted(prochainId++), T0.minusMinutes(5), "192.0.2.10", "Test");
    sessionsEnBase.add(session);
    return session;
  }

  private static Role role(Long id, String code, String libelle, boolean plateforme) {
    Role role = mock(Role.class);
    when(role.getId()).thenReturn(id);
    when(role.getCode()).thenReturn(code);
    when(role.getLibelle()).thenReturn(libelle);
    when(role.getEcoleId()).thenReturn(null);
    when(role.accorde(anyString())).thenReturn(false);
    when(role.accorde(Permission.ECOLE_GERER)).thenReturn(plateforme);
    return role;
  }
}
