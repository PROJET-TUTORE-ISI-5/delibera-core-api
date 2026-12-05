package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.securite.config.AmorcageProprietes;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

class AmorcageAdministrateurTest {

  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-12-05T09:00:00Z"));
  private UtilisateurRepository utilisateurs;
  private RoleRepository roles;
  private EmissionLienActivation liens;
  private AuditService audit;
  private Role plateforme;

  @BeforeEach
  void preparer() {
    utilisateurs = mock(UtilisateurRepository.class);
    roles = mock(RoleRepository.class);
    liens = mock(EmissionLienActivation.class);
    audit = mock(AuditService.class);
    plateforme = rolePlateforme();
    when(roles.findByCodeAndEcoleIdIsNull("ADMIN_PLATEFORME")).thenReturn(Optional.of(plateforme));
    when(utilisateurs.administrateursPlateforme()).thenReturn(List.of());
    when(utilisateurs.save(any())).thenAnswer(i -> {
      Object utilisateur = i.getArgument(0);
      ReflectionTestUtils.setField(utilisateur, "id", 1L);
      return utilisateur;
    });
  }

  private AmorcageAdministrateur amorcage(String email, String prenom, String nom) {
    return new AmorcageAdministrateur(new AmorcageProprietes(email, prenom, nom), utilisateurs,
        roles, liens, audit, mock(TransactionTemplate.class), horloge);
  }

  @Test
  void baseVideEtAdresseDefinieCreentLAdministrateurEnAttenteDActivation() {
    amorcage(" Admin@Delibera.CM ", "Ada", "Admin").amorcer();

    ArgumentCaptor<Utilisateur> capture = ArgumentCaptor.forClass(Utilisateur.class);
    verify(utilisateurs).save(capture.capture());
    Utilisateur admin = capture.getValue();
    assertThat(admin.getEmail()).isEqualTo("admin@delibera.cm");
    assertThat(admin.getEcoleId()).isNull();
    assertThat(admin.estEnAttenteActivation()).isTrue();
    assertThat(admin.getAffectations()).singleElement().satisfies(a -> {
      assertThat(a.getRole()).isSameAs(plateforme);
      assertThat(a.getTypePerimetre()).isEqualTo(TypePerimetre.ECOLE);
      assertThat(a.getPerimetreId()).isNull();
      assertThat(a.getDateDebut()).isEqualTo(LocalDate.of(2026, 12, 5));
      assertThat(a.getDateFin()).isNull();
    });
    verify(audit).journaliser(eq("COMPTE_CREE"), eq("Utilisateur"), eq(1L), any(), any(), any(),
        any(), any());
    verify(liens).emettre(admin);
  }

  @Test
  void unAdministrateurExistantRendLesVariablesSansEffet() {
    Utilisateur existant = adminActive();
    when(utilisateurs.administrateursPlateforme()).thenReturn(List.of(existant));

    amorcage("autre@delibera.cm", "Autre", "Admin").amorcer();

    verify(utilisateurs, never()).save(any());
    verify(liens, never()).emettre(any());
  }

  @Test
  void unAdministrateurNonActiveSansLienValableEnRecoitUnNouveau() {
    Utilisateur enAttente = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    when(utilisateurs.administrateursPlateforme()).thenReturn(List.of(enAttente));
    when(liens.aUnLienValide(enAttente)).thenReturn(false);

    amorcage("admin@delibera.cm", "Ada", "Admin").amorcer();

    verify(liens).emettre(enAttente);
    verify(utilisateurs, never()).save(any());
  }

  @Test
  void unAdministrateurNonActiveAvecUnLienValableNeRecoitRien() {
    Utilisateur enAttente = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    when(utilisateurs.administrateursPlateforme()).thenReturn(List.of(enAttente));
    when(liens.aUnLienValide(enAttente)).thenReturn(true);

    amorcage(null, null, null).amorcer();

    verify(liens, never()).emettre(any());
  }

  @Test
  void sansVariableOuAvecDesValeursInvalidesAucunCompteNEstCree() {
    amorcage(null, null, null).amorcer();
    amorcage("  ", "Ada", "Admin").amorcer();
    amorcage("pas-une-adresse", "Ada", "Admin").amorcer();
    amorcage("admin@delibera.cm", null, "Admin").amorcer();

    verify(utilisateurs, never()).save(any());
    verify(liens, never()).emettre(any());
  }

  @Test
  void uneAdresseDejaPriseParUnCompteDEcoleNeCreeRien() {
    when(utilisateurs.existsByEmail("paul@sji.cm")).thenReturn(true);

    amorcage("Paul@SJI.cm", "Paul", "Mbida").amorcer();

    verify(utilisateurs, never()).save(any());
  }

  @Test
  void uneErreurNeBloquePasLeDemarrage() {
    TransactionTemplate transactions = mock(TransactionTemplate.class);
    doThrow(new IllegalStateException("SMTP")).when(transactions).executeWithoutResult(any());
    AmorcageAdministrateur amorcage = new AmorcageAdministrateur(
        new AmorcageProprietes("admin@delibera.cm", "Ada", "Admin"), utilisateurs, roles, liens,
        audit, transactions, horloge);

    assertThatCode(() -> amorcage.run(null)).doesNotThrowAnyException();
  }

  private static Role rolePlateforme() {
    Role role = mock(Role.class);
    when(role.getEcoleId()).thenReturn(null);
    when(role.accorde(Permission.ECOLE_GERER)).thenReturn(true);
    return role;
  }

  private static Utilisateur adminActive() {
    Utilisateur admin = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    admin.changerMotDePasse("$2a$04$empreinte", java.time.LocalDateTime.now());
    return admin;
  }
}
