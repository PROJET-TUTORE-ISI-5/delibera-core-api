package com.delibera.ecole.domaine;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.DateTimeException;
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
  @Column(nullable = false, length = 20)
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
   * @throws RegleMetierException {@code FUSEAU_HORAIRE_INVALIDE} si le fuseau n'est pas un
   *     identifiant IANA connu ; {@code NOM_OBLIGATOIRE}, {@code SIGLE_INVALIDE}
   */
  public Ecole(String code, String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification, LocalDate dateAdhesion) {
    this.code = Objects.requireNonNull(code, "code");
    this.nom = nomValide(nom);
    this.sigle = sigleValide(sigle);
    this.fuseauHoraire = fuseauValide(fuseauHoraire);
    this.doubleAuthentification = doubleAuthentification;
    this.dateAdhesion = Objects.requireNonNull(dateAdhesion, "dateAdhesion");
    this.statut = StatutEcole.ACTIVE;
  }

  /**
   * Modifie l'école depuis la console de la plateforme (CU15). Le code, le sigle et la date
   * d'adhésion ne changent pas ici.
   */
  public void modifier(String nom, String fuseauHoraire, boolean doubleAuthentification) {
    this.nom = nomValide(nom);
    this.fuseauHoraire = fuseauValide(fuseauHoraire);
    this.doubleAuthentification = doubleAuthentification;
  }

  /**
   * Remplace un ancien code qui ne peut pas servir d'adresse (décision 0053). Le service vérifie
   * le nouveau code et son unicité.
   */
  public void corrigerCode(String nouveauCode) {
    this.code = Objects.requireNonNull(nouveauCode, "code");
  }

  /**
   * Réglages de l'administrateur de l'école (« Paramétrer son école »). Le code et le statut
   * restent réservés à la plateforme.
   */
  public void parametrer(String nom, String sigle, String fuseauHoraire,
      boolean doubleAuthentification) {
    modifier(nom, fuseauHoraire, doubleAuthentification);
    this.sigle = sigleValide(sigle);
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
    try {
      return ZoneId.of(Objects.requireNonNull(fuseauHoraire, "fuseauHoraire").strip()).getId();
    } catch (DateTimeException e) {
      throw new RegleMetierException("FUSEAU_HORAIRE_INVALIDE",
          "Le fuseau horaire « " + fuseauHoraire + " » n'existe pas (exemple : Africa/Douala).");
    }
  }

  private static String nomValide(String nom) {
    if (nom == null || nom.isBlank()) {
      throw new RegleMetierException("NOM_OBLIGATOIRE", "Le nom de l'école est obligatoire.");
    }
    return nom.strip();
  }

  private static String sigleValide(String sigle) {
    String s = sigle == null ? "" : sigle.strip();
    if (s.length() < 2 || s.length() > 12) {
      throw new RegleMetierException("SIGLE_INVALIDE",
          "Le sigle compte de 2 à 12 caractères.");
    }
    return s;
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
