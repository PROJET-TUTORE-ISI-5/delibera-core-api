package com.delibera.ecole.domaine;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * École cliente de la plateforme (module M2, cahier de conception §6.1.1).
 *
 * <p>Elle hérite de {@link EntiteBase}, et non de {@code EntiteEcole} : c'est la racine de
 * l'isolation. Chaque école est un client autonome ; ses données ne sont jamais partagées avec
 * une autre école (BNF12).
 */
@Entity
@Table(name = "ecole")
public class Ecole extends EntiteBase {

  /** Code unique sur toute la plateforme, par exemple {@code SJI}. */
  @Column(nullable = false, updatable = false, length = 20)
  private String code;

  @Column(nullable = false, length = 150)
  private String nom;

  /** Sigle affiché à côté du nom et en tête des PV, de 2 à 12 caractères. */
  @Column(nullable = false, length = 12)
  private String sigle;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatutEcole statut;

  @Column(name = "date_adhesion", nullable = false)
  private LocalDate dateAdhesion;

  /** Exige le code TOTP à la connexion des utilisateurs de l'école (M1). */
  @Column(name = "double_authentification", nullable = false)
  private boolean doubleAuthentification;

  /** Identifiant IANA du fuseau, par exemple {@code Africa/Douala}, pour afficher les dates. */
  @Column(name = "fuseau_horaire", nullable = false, length = 64)
  private String fuseauHoraire;

  /** Réservé à JPA. */
  protected Ecole() {}

  /**
   * Crée une école active.
   *
   * @throws IllegalArgumentException si le fuseau horaire n'est pas un identifiant IANA connu
   */
  public Ecole(String code, String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification, LocalDate dateAdhesion) {
    this.code = Objects.requireNonNull(code, "code");
    this.nom = Objects.requireNonNull(nom, "nom");
    this.sigle = Objects.requireNonNull(sigle, "sigle");
    this.fuseauHoraire = fuseauValide(fuseauHoraire);
    this.doubleAuthentification = doubleAuthentification;
    this.dateAdhesion = Objects.requireNonNull(dateAdhesion, "dateAdhesion");
    this.statut = StatutEcole.ACTIVE;
  }

  /** Rend l'école de nouveau accessible à ses utilisateurs (CU15). */
  public void activer() {
    statut = StatutEcole.ACTIVE;
  }

  /**
   * Suspend l'école (CU15) : ses utilisateurs ne peuvent plus se connecter. Ses données sont
   * conservées. Le motif est inscrit au journal d'audit par le service, pas dans l'école.
   *
   * @throws RegleMetierException {@code MOTIF_OBLIGATOIRE} si le motif est absent ou vide
   */
  public void suspendre(String motif) {
    if (motif == null || motif.isBlank()) {
      throw new RegleMetierException("MOTIF_OBLIGATOIRE",
          "Le motif de la suspension est obligatoire.");
    }
    statut = StatutEcole.SUSPENDUE;
  }

  /** Indique si les utilisateurs de l'école peuvent se connecter. */
  public boolean estActive() {
    return statut == StatutEcole.ACTIVE;
  }

  private static String fuseauValide(String fuseauHoraire) {
    Objects.requireNonNull(fuseauHoraire, "fuseauHoraire");
    return ZoneId.of(fuseauHoraire).getId();
  }

  public String getCode() {
    return code;
  }

  public String getNom() {
    return nom;
  }

  public String getSigle() {
    return sigle;
  }

  public StatutEcole getStatut() {
    return statut;
  }

  public LocalDate getDateAdhesion() {
    return dateAdhesion;
  }

  public boolean isDoubleAuthentification() {
    return doubleAuthentification;
  }

  public String getFuseauHoraire() {
    return fuseauHoraire;
  }
}
