package com.delibera.securite.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Permission élémentaire (cahier d'analyse §3.5). Les 18 permissions sont créées par la migration
 * {@code V5} et ne changent pas : l'application ne les crée ni ne les modifie.
 */
@Entity
@Immutable
@Table(name = "permission")
public class Permission extends EntiteBase {

  /** La seule permission réservée à l'administrateur de la plateforme. */
  public static final String ECOLE_GERER = "ECOLE_GERER";

  /** Consultation du journal d'audit (M9, CU11). */
  public static final String AUDIT_CONSULTER = "AUDIT_CONSULTER";

  @Column(nullable = false, updatable = false, length = 40)
  private String code;

  @Column(nullable = false, updatable = false, length = 150)
  private String libelle;

  /** Module concerné, de {@code M1} à {@code M10}. */
  @Column(nullable = false, updatable = false, length = 3)
  private String module;

  /** Réservé à JPA. */
  protected Permission() {}

  /** Pour les tests : en base, les permissions viennent de la migration. */
  public Permission(String code, String libelle, String module) {
    this.code = code;
    this.libelle = libelle;
    this.module = module;
  }

  /** Indique si la permission est réservée à l'administrateur de la plateforme. */
  public boolean estReserveeALaPlateforme() {
    return ECOLE_GERER.equals(code);
  }

  public String getCode() {
    return code;
  }

  public String getLibelle() {
    return libelle;
  }

  public String getModule() {
    return module;
  }
}
