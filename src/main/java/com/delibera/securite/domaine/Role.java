package com.delibera.securite.domaine;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Rôle : un ensemble nommé de permissions (SPEC M1, section 5).
 *
 * <p>Un rôle prédéfini n'a pas d'école et ne se modifie pas ; il se duplique pour créer une
 * variante. Un rôle personnalisé appartient à une école et ne peut jamais porter
 * {@code ECOLE_GERER}. Membre et président du jury ne sont pas des rôles (décision 0006).
 */
@Entity
@Table(name = "role")
public class Role extends EntiteBase {

  @Column(nullable = false, updatable = false, length = 40)
  private String code;

  @Column(nullable = false, length = 100)
  private String libelle;

  @Column(nullable = false, updatable = false)
  private boolean predefini;

  /** Nul pour un rôle prédéfini. Filtré explicitement par les requêtes (pas d'EntiteEcole). */
  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  @ManyToMany
  @JoinTable(name = "role_permission",
      joinColumns = @JoinColumn(name = "role_id"),
      inverseJoinColumns = @JoinColumn(name = "permission_id"))
  private Set<Permission> permissions = new HashSet<>();

  /** Réservé à JPA. */
  protected Role() {}

  /** Crée un rôle personnalisé, sans permission, dans l'école donnée. */
  public Role(String code, String libelle, Long ecoleId) {
    this.code = obligatoire(code, "CODE_OBLIGATOIRE", "Le code du rôle est obligatoire.")
        .toUpperCase();
    this.libelle = obligatoire(libelle, "LIBELLE_OBLIGATOIRE",
        "Le libellé du rôle est obligatoire.");
    this.ecoleId = Objects.requireNonNull(ecoleId, "Un rôle personnalisé appartient à une école");
    this.predefini = false;
  }

  /** Rôle prédéfini, pour les tests du domaine : en base, ils viennent de la migration V5. */
  static Role predefini(String code, String libelle, Permission... permissions) {
    Role role = new Role();
    role.code = code;
    role.libelle = libelle;
    role.predefini = true;
    role.permissions.addAll(Set.of(permissions));
    return role;
  }

  /** Accorde une permission au rôle. */
  public void accorder(Permission permission) {
    verifierModifiable();
    if (permission.estReserveeALaPlateforme()) {
      throw new RegleMetierException("PERMISSION_RESERVEE_PLATEFORME",
          "La permission " + permission.getCode() + " n'est jamais proposée à une école.");
    }
    permissions.add(permission);
  }

  /** Retire une permission du rôle. */
  public void retirer(Permission permission) {
    verifierModifiable();
    permissions.remove(permission);
  }

  /** Change le libellé du rôle. */
  public void renommer(String libelle) {
    verifierModifiable();
    this.libelle = obligatoire(libelle, "LIBELLE_OBLIGATOIRE",
        "Le libellé du rôle est obligatoire.");
  }

  /**
   * Crée, dans l'école donnée, un rôle personnalisé qui reprend les permissions de celui-ci.
   * {@code ECOLE_GERER} n'est jamais recopiée.
   */
  public Role dupliquer(String code, String libelle, Long ecoleId) {
    Role copie = new Role(code, libelle, ecoleId);
    permissions.stream()
        .filter(permission -> !permission.estReserveeALaPlateforme())
        .forEach(copie.permissions::add);
    return copie;
  }

  /** Indique si le rôle accorde la permission dont le code est donné. */
  public boolean accorde(String codePermission) {
    return permissions.stream().anyMatch(p -> p.getCode().equals(codePermission));
  }

  private void verifierModifiable() {
    if (predefini) {
      throw new RegleMetierException("ROLE_PREDEFINI_NON_MODIFIABLE",
          "Un rôle prédéfini est en lecture seule : dupliquez-le pour créer une variante.");
    }
  }

  private static String obligatoire(String valeur, String code, String message) {
    if (valeur == null || valeur.isBlank()) {
      throw new RegleMetierException(code, message);
    }
    return valeur.strip();
  }

  public String getCode() {
    return code;
  }

  public String getLibelle() {
    return libelle;
  }

  public boolean isPredefini() {
    return predefini;
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  public Set<Permission> getPermissions() {
    return Collections.unmodifiableSet(permissions);
  }
}
