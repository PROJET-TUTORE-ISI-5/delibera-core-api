package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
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
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.repository.AffectationRoleRepository;
import com.delibera.securite.repository.PermissionRepository;
import com.delibera.securite.repository.RoleRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** CU16 : rôles personnalisés, rôles prédéfinis en lecture seule, ECOLE_GERER jamais accordée. */
class RoleServiceImplTest {

  private static final Long SJI = 7L;

  private final Map<String, Permission> catalogue = Stream.of(
          new Permission("ECOLE_GERER", "Gérer les écoles", "M2"),
          new Permission("DONNEES_IMPORTER", "Importer", "M5"),
          new Permission("STATS_CONSULTER", "Statistiques", "M8"),
          new Permission("AUDIT_CONSULTER", "Journal", "M9"))
      .peek(p -> ReflectionTestUtils.setField(p, "id", (long) p.getCode().hashCode()))
      .collect(java.util.stream.Collectors.toMap(Permission::getCode, p -> p));
  private final List<Role> rolesEnBase = new ArrayList<>();

  private RoleRepository roles;
  private AffectationRoleRepository affectations;
  private AuditService audit;
  private RoleServiceImpl service;
  private Role auditeur;
  private Role plateforme;

  @BeforeEach
  void preparer() {
    ContexteEcole.definir(SJI);
    roles = mock(RoleRepository.class);
    affectations = mock(AffectationRoleRepository.class);
    audit = mock(AuditService.class);
    PermissionRepository permissions = mock(PermissionRepository.class);
    when(permissions.findAllByOrderByModuleAscCodeAsc())
        .thenReturn(List.copyOf(catalogue.values()));
    when(permissions.findByCodeIn(anyList())).thenAnswer(i -> i.<List<String>>getArgument(0)
        .stream().filter(catalogue::containsKey).map(catalogue::get).toList());
    when(roles.visiblesPar(any())).thenAnswer(i -> rolesEnBase.stream()
        .filter(r -> r.getEcoleId() == null || r.getEcoleId().equals(i.getArgument(0)))
        .toList());
    when(roles.visibleParId(any(), any())).thenAnswer(i -> rolesEnBase.stream()
        .filter(r -> r.getId().equals(i.getArgument(0))
            && (r.getEcoleId() == null || r.getEcoleId().equals(i.getArgument(1))))
        .findFirst());
    when(roles.save(any())).thenAnswer(i -> enregistrer(i.getArgument(0)));

    auditeur = predefini(3L, "AUDITEUR", "Auditeur", "STATS_CONSULTER", "AUDIT_CONSULTER");
    plateforme = predefini(1L, "ADMIN_PLATEFORME", "Administrateur de la plateforme",
        "ECOLE_GERER");
    service = new RoleServiceImpl(roles, permissions, affectations, audit);
  }

  @AfterEach
  void nettoyer() {
    ContexteEcole.effacer();
  }

  @Test
  void unRolePersonnaliseSeCreeDansLEcoleAvecSesPermissions() {
    RoleVue role = service.creer("responsable_scolarite", "Responsable de la scolarité",
        List.of("DONNEES_IMPORTER", "STATS_CONSULTER"));

    assertThat(role.code()).isEqualTo("RESPONSABLE_SCOLARITE");
    assertThat(role.predefini()).isFalse();
    assertThat(role.permissions()).containsExactly("DONNEES_IMPORTER", "STATS_CONSULTER");
    assertThat(rolesEnBase).anyMatch(r -> SJI.equals(r.getEcoleId()));
    verify(audit).journaliser(eq("ROLE_CREE"), eq("Role"), eq(role.id()), isNull(), anyString(),
        isNull(), isNull(), any());
  }

  @Test
  void unRolePersonnaliseNePeutPasContenirEcoleGerer() {
    assertCode(() -> service.creer("PIRATE", "Pirate", List.of("ECOLE_GERER")),
        "PERMISSION_RESERVEE_PLATEFORME");
  }

  @Test
  void unePermissionInconnueEstRefusee() {
    assertCode(() -> service.creer("X", "X", List.of("DONNEES_IMPORTER", "INVENTEE")),
        "PERMISSION_INCONNUE");
  }

  @Test
  void unCodeDejaUtiliseParLEcoleOuUnRolePredefiniEstRefuse() {
    service.creer("GESTION", "Gestion", List.of());

    assertCode(() -> service.creer("gestion", "Autre", List.of()), "CODE_ROLE_DEJA_UTILISE");
    assertCode(() -> service.creer("AUDITEUR", "Auditeur bis", List.of()),
        "CODE_ROLE_DEJA_UTILISE");
  }

  @Test
  void laModificationRemplaceLibelleEtPermissions() {
    RoleVue cree = service.creer("GESTION", "Gestion", List.of("DONNEES_IMPORTER"));

    RoleVue modifie = service.modifier(cree.id(), "Gestion des données",
        List.of("STATS_CONSULTER", "AUDIT_CONSULTER"));

    assertThat(modifie.libelle()).isEqualTo("Gestion des données");
    assertThat(modifie.permissions()).containsExactly("AUDIT_CONSULTER", "STATS_CONSULTER");
    verify(audit).journaliser(eq("ROLE_MODIFIE"), eq("Role"), eq(cree.id()), isNull(),
        anyString(), isNull(), any(), any());
  }

  @Test
  void unRolePredefiniNeSeModifieNiNeSeSupprime() {
    assertCode(() -> service.modifier(3L, "Autre", List.of()), "ROLE_PREDEFINI_NON_MODIFIABLE");
    assertCode(() -> service.supprimer(3L), "ROLE_PREDEFINI_NON_MODIFIABLE");
  }

  @Test
  void unRoleEncoreAttribueNeSeSupprimePas() {
    RoleVue cree = service.creer("GESTION", "Gestion", List.of());
    when(affectations.existsByRoleId(cree.id())).thenReturn(true);

    assertCode(() -> service.supprimer(cree.id()), "ROLE_ATTRIBUE");
    verify(roles, never()).delete(any());
  }

  @Test
  void unRoleNonAttribueSeSupprime() {
    RoleVue cree = service.creer("GESTION", "Gestion", List.of());

    service.supprimer(cree.id());

    verify(roles).delete(any(Role.class));
    verify(audit).journaliser(eq("ROLE_SUPPRIME"), eq("Role"), eq(cree.id()), isNull(),
        anyString(), isNull(), any(), isNull());
  }

  @Test
  void unRolePredefiniSeDupliqueDansLEcole() {
    RoleVue copie = service.dupliquer(3L, "AUDITEUR_EXTERNE", "Auditeur externe");

    assertThat(copie.predefini()).isFalse();
    assertThat(copie.permissions()).containsExactly("AUDIT_CONSULTER", "STATS_CONSULTER");
    assertCode(() -> service.dupliquer(3L, "AUDITEUR", "Encore"), "CODE_ROLE_DEJA_UTILISE");
  }

  @Test
  void leRoleDeLaPlateformeEstInvisiblePourUneEcole() {
    assertThat(service.lister()).extracting(RoleVue::code).containsExactly("AUDITEUR");
    assertCode(() -> service.dupliquer(1L, "COPIE", "Copie"), "RESSOURCE_INTROUVABLE");
    assertThat(plateforme.accorde("ECOLE_GERER")).isTrue();
  }

  @Test
  void leRoleDUneAutreEcoleEstIntrouvable() {
    Role autre = new Role("AUTRE", "Autre école", 99L);
    enregistrer(autre);

    assertCode(() -> service.modifier(autre.getId(), "X", List.of()), "RESSOURCE_INTROUVABLE");
    assertCode(() -> service.supprimer(autre.getId()), "RESSOURCE_INTROUVABLE");
  }

  @Test
  void ecoleGererNEstPasProposeeAuxEcoles() {
    assertThat(service.listerPermissions()).extracting(PermissionVue::code)
        .doesNotContain("ECOLE_GERER")
        .hasSize(3);
  }

  @Test
  void unCompteSansEcoleNeGerePasDeRoles() {
    ContexteEcole.effacer();

    assertThatThrownBy(() -> service.creer("X", "X", List.of()))
        .isInstanceOf(AccesRefuseException.class);
  }

  private Role predefini(Long id, String code, String libelle, String... permissions) {
    Role role = mock(Role.class);
    List<Permission> accordees = Stream.of(permissions).map(catalogue::get).toList();
    when(role.getId()).thenReturn(id);
    when(role.getCode()).thenReturn(code);
    when(role.getLibelle()).thenReturn(libelle);
    when(role.isPredefini()).thenReturn(true);
    when(role.getEcoleId()).thenReturn(null);
    when(role.getPermissions()).thenReturn(java.util.Set.copyOf(accordees));
    when(role.accorde(anyString())).thenAnswer(i -> Stream.of(permissions)
        .anyMatch(p -> p.equals(i.getArgument(0))));
    when(role.dupliquer(anyString(), anyString(), any())).thenAnswer(i -> {
      Role copie = new Role(i.getArgument(0), i.getArgument(1), i.getArgument(2));
      accordees.stream().filter(p -> !p.estReserveeALaPlateforme()).forEach(copie::accorder);
      return copie;
    });
    org.mockito.Mockito.doThrow(new com.delibera.commun.erreur.RegleMetierException(
        "ROLE_PREDEFINI_NON_MODIFIABLE", "Lecture seule")).when(role).renommer(any());
    rolesEnBase.add(role);
    return role;
  }

  private Role enregistrer(Role role) {
    if (role.getId() == null) {
      ReflectionTestUtils.setField(role, "id", 100L + rolesEnBase.size());
      rolesEnBase.add(role);
    }
    return role;
  }

  private static void assertCode(ThrowingCallable appel, String code) {
    assertThatThrownBy(appel)
        .isInstanceOf(ExceptionMetier.class)
        .satisfies(e -> assertThat(((ExceptionMetier) e).getCode()).isEqualTo(code));
  }
}
