package com.delibera.securite.domaine;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Attribution d'un rôle à un utilisateur, sur un périmètre et une période (SPEC M1, section 5).
 * Elle se crée par {@link Utilisateur#affecter}.
 */
@Entity
@Table(name = "affectation_role")
public class AffectationRole extends EntiteBase {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "utilisateur_id", nullable = false, updatable = false)
  private Utilisateur utilisateur;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "role_id", nullable = false, updatable = false)
  private Role role;

  @Enumerated(EnumType.STRING)
  @Column(name = "type_perimetre", nullable = false, length = 10)
  private TypePerimetre typePerimetre;

  /** Identifiant du cycle ou du niveau ; nul pour {@code ECOLE}. Sans clé étrangère (0002). */
  @Column(name = "perimetre_id")
  private Long perimetreId;

  @Column(name = "date_debut", nullable = false)
  private LocalDate dateDebut;

  @Column(name = "date_fin")
  private LocalDate dateFin;

  /** École où vaut l'affectation (décision 0044) ; nulle pour l'administrateur de la plateforme. */
  @Column(name = "ecole_id", updatable = false)
  private Long ecoleId;

  /** Réservé à JPA. */
  protected AffectationRole() {}

  AffectationRole(Utilisateur utilisateur, Role role, Long ecoleId, TypePerimetre typePerimetre,
      Long perimetreId, LocalDate dateDebut, LocalDate dateFin) {
    Objects.requireNonNull(typePerimetre, "typePerimetre");
    if ((typePerimetre == TypePerimetre.ECOLE) != (perimetreId == null)) {
      throw new RegleMetierException("PERIMETRE_INVALIDE", typePerimetre == TypePerimetre.ECOLE
          ? "Une affectation sur toute l'école ne vise ni cycle ni niveau."
          : "Indiquez le cycle ou le niveau visé.");
    }
    if (dateDebut == null) {
      throw new RegleMetierException("DATE_DEBUT_OBLIGATOIRE",
          "La date de début de l'affectation est obligatoire.");
    }
    if (dateFin != null && dateFin.isBefore(dateDebut)) {
      throw new RegleMetierException("PERIODE_INVALIDE",
          "La date de fin précède la date de début.");
    }
    this.utilisateur = utilisateur;
    this.role = role;
    this.ecoleId = ecoleId;
    this.typePerimetre = typePerimetre;
    this.perimetreId = perimetreId;
    this.dateDebut = dateDebut;
    this.dateFin = dateFin;
  }

  /** Indique si l'affectation vaut dans l'école donnée (décision 0044). */
  public boolean vautDans(Long ecole) {
    return Objects.equals(ecoleId, ecole);
  }

  public Long getEcoleId() {
    return ecoleId;
  }

  /** Indique si l'affectation vaut le jour donné (bornes comprises). */
  public boolean estValide(LocalDate jour) {
    return !jour.isBefore(dateDebut) && (dateFin == null || !jour.isAfter(dateFin));
  }

  /** Indique si le périmètre de l'affectation couvre la cible (algorithme A8, {@code couvre}). */
  public boolean couvre(Cible cible) {
    return switch (typePerimetre) {
      case ECOLE -> true;
      case CYCLE -> cible != null && perimetreId.equals(cible.cycleId());
      case NIVEAU -> cible != null && perimetreId.equals(cible.niveauId());
    };
  }

  public Utilisateur getUtilisateur() {
    return utilisateur;
  }

  public Role getRole() {
    return role;
  }

  public TypePerimetre getTypePerimetre() {
    return typePerimetre;
  }

  public Long getPerimetreId() {
    return perimetreId;
  }

  public LocalDate getDateDebut() {
    return dateDebut;
  }

  public LocalDate getDateFin() {
    return dateFin;
  }
}
