package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.securite.domaine.Permission;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.repository.AffectationRoleRepository;
import com.delibera.securite.repository.PermissionRepository;
import com.delibera.securite.repository.RoleRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link RoleService} (CU16). */
@Service
@Transactional(readOnly = true)
class RoleServiceImpl implements RoleService {

  private static final String ENTITE = "Role";

  private final RoleRepository roles;
  private final PermissionRepository permissions;
  private final AffectationRoleRepository affectations;
  private final AuditService audit;

  RoleServiceImpl(RoleRepository roles, PermissionRepository permissions,
      AffectationRoleRepository affectations, AuditService audit) {
    this.roles = roles;
    this.permissions = permissions;
    this.affectations = affectations;
    this.audit = audit;
  }

  @Override
  public List<RoleVue> lister() {
    return roles.visiblesPar(ecole()).stream()
        .filter(role -> !role.accorde(Permission.ECOLE_GERER))
        .map(RoleServiceImpl::vue)
        .toList();
  }

  @Override
  public List<PermissionVue> listerPermissions() {
    return permissions.findAllByOrderByModuleAscCodeAsc().stream()
        .filter(permission -> !permission.estReserveeALaPlateforme())
        .map(p -> new PermissionVue(p.getCode(), p.getLibelle(), p.getModule()))
        .toList();
  }

  @Override
  @Transactional
  public RoleVue creer(String code, String libelle, List<String> codesPermissions) {
    Long ecoleId = ecole();
    Role role = new Role(code, libelle, ecoleId);
    exigerCodeLibre(role.getCode(), ecoleId);
    permissionsDemandees(codesPermissions).forEach(role::accorder);
    roles.save(role);
    audit.journaliser("ROLE_CREE", ENTITE, role.getId(), null, resume(role), null, null,
        etat(role));
    return vue(role);
  }

  @Override
  @Transactional
  public RoleVue modifier(Long roleId, String libelle, List<String> codesPermissions) {
    Role role = visible(roleId);
    Map<String, Object> avant = etat(role);
    role.renommer(libelle);
    Set<Permission> voulues = permissionsDemandees(codesPermissions);
    new ArrayList<>(role.getPermissions()).stream()
        .filter(permission -> !voulues.contains(permission))
        .forEach(role::retirer);
    voulues.forEach(role::accorder);
    audit.journaliser("ROLE_MODIFIE", ENTITE, role.getId(), null, resume(role), null, avant,
        etat(role));
    return vue(role);
  }

  @Override
  @Transactional
  public void supprimer(Long roleId) {
    Role role = visible(roleId);
    if (role.isPredefini()) {
      throw new RegleMetierException("ROLE_PREDEFINI_NON_MODIFIABLE",
          "Un rôle prédéfini ne se supprime pas.");
    }
    if (affectations.existsByRoleId(roleId)) {
      throw new ConflitException("ROLE_ATTRIBUE",
          "Ce rôle est encore attribué : retirez-le des comptes avant de le supprimer.");
    }
    Map<String, Object> avant = etat(role);
    roles.delete(role);
    audit.journaliser("ROLE_SUPPRIME", ENTITE, roleId, null, resume(role), null, avant, null);
  }

  @Override
  @Transactional
  public RoleVue dupliquer(Long roleId, String code, String libelle) {
    Long ecoleId = ecole();
    Role modele = visible(roleId);
    Role copie = modele.dupliquer(code, libelle, ecoleId);
    exigerCodeLibre(copie.getCode(), ecoleId);
    roles.save(copie);
    audit.journaliser("ROLE_CREE", ENTITE, copie.getId(), null,
        resume(copie) + " (copie de " + modele.getCode() + ")", null, null, etat(copie));
    return vue(copie);
  }

  // --- Outils ---

  /** École de l'utilisateur connecté ; un compte sans école ne gère pas de rôles. */
  private static Long ecole() {
    return ContexteEcole.ecoleCourante().orElseThrow(() ->
        new AccesRefuseException("Les rôles se gèrent depuis un compte d'école."));
  }

  /** Rôle prédéfini ou de l'école ; jamais le rôle de la plateforme. */
  private Role visible(Long roleId) {
    return roles.visibleParId(roleId, ecole())
        .filter(role -> !role.accorde(Permission.ECOLE_GERER))
        .orElseThrow(() -> new RessourceIntrouvableException("Rôle", roleId));
  }

  /** Un code ne peut pas reprendre celui d'un rôle de l'école ni d'un rôle prédéfini. */
  private void exigerCodeLibre(String code, Long ecoleId) {
    boolean pris = roles.visiblesPar(ecoleId).stream()
        .anyMatch(role -> role.getCode().equals(code));
    if (pris) {
      throw new ConflitException("CODE_ROLE_DEJA_UTILISE",
          "Le code " + code + " est déjà utilisé par un autre rôle.");
    }
  }

  private Set<Permission> permissionsDemandees(List<String> codes) {
    Set<String> demandes = new LinkedHashSet<>();
    if (codes != null) {
      codes.stream()
          .filter(code -> code != null && !code.isBlank())
          .map(code -> code.strip().toUpperCase(Locale.ROOT))
          .forEach(demandes::add);
    }
    if (demandes.isEmpty()) {
      return Set.of();
    }
    List<Permission> trouvees = permissions.findByCodeIn(List.copyOf(demandes));
    if (trouvees.size() != demandes.size()) {
      Set<String> inconnues = new LinkedHashSet<>(demandes);
      trouvees.forEach(permission -> inconnues.remove(permission.getCode()));
      throw new RegleMetierException("PERMISSION_INCONNUE",
          "Permission inconnue : " + String.join(", ", inconnues) + ".");
    }
    return new LinkedHashSet<>(trouvees);
  }

  static RoleVue vue(Role role) {
    return new RoleVue(role.getId(), role.getCode(), role.getLibelle(), role.isPredefini(),
        codes(role));
  }

  private static List<String> codes(Role role) {
    return role.getPermissions().stream().map(Permission::getCode).sorted().toList();
  }

  private static String resume(Role role) {
    return role.getCode() + " – " + role.getLibelle();
  }

  private static Map<String, Object> etat(Role role) {
    Map<String, Object> etat = new LinkedHashMap<>();
    etat.put("code", role.getCode());
    etat.put("libelle", role.getLibelle());
    etat.put("permissions", codes(role));
    return etat;
  }
}
