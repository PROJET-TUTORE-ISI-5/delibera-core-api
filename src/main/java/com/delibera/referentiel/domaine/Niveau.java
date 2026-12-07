package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Niveau d'étude d'un cycle, par exemple Ing 3 (BF02, CU01).
 *
 * <p>Les niveaux forment une chaîne par la relation « précéder » (0..1 / 0..1) : le niveau
 * suivant peut appartenir à un autre cycle (L3 → M1), et un niveau sans suivant est une sortie de
 * parcours. Le caractère diplômant est indépendant du niveau suivant : L3 est diplômant et a un
 * suivant.
 */
@Entity
@Table(name = "niveau")
public class Niveau extends EntiteEcole {

  /** Code d'erreur d'une chaîne de niveaux suivants qui reviendrait sur elle-même. */
  public static final String CHAINE_NIVEAUX_EN_BOUCLE = "CHAINE_NIVEAUX_EN_BOUCLE";

  @Column(nullable = false, length = 20)
  private String code;

  @Column(nullable = false)
  private int numero;

  @Column(nullable = false, length = 150)
  private String libelle;

  @Column(nullable = false)
  private boolean diplomant;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cycle_id", nullable = false)
  private Cycle cycle;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "niveau_suivant_id")
  private Niveau niveauSuivant;

  /** Réservé à JPA. */
  protected Niveau() {}

  public Niveau(String code, int numero, String libelle, boolean diplomant, Cycle cycle) {
    modifier(code, numero, libelle, diplomant, cycle);
  }

  /** Remplace les informations du niveau, sans toucher à son niveau suivant. */
  public void modifier(String code, int numero, String libelle, boolean diplomant, Cycle cycle) {
    this.code = Objects.requireNonNull(code, "code");
    this.numero = numero;
    this.libelle = Objects.requireNonNull(libelle, "libelle");
    this.diplomant = diplomant;
    this.cycle = Objects.requireNonNull(cycle, "cycle");
  }

  /**
   * Définit le niveau suivant, ou le retire avec {@code null}.
   *
   * <p>La chaîne des niveaux suivants ne forme jamais de boucle (SPEC.md de M3, section 6, validé
   * le 05/12/2026) : un niveau ne peut pas être son propre suivant, ni revenir sur lui-même plus
   * loin dans la chaîne.
   *
   * @throws RegleMetierException {@code CHAINE_NIVEAUX_EN_BOUCLE} si la chaîne bouclerait
   */
  public void definirNiveauSuivant(Niveau suivant) {
    Niveau courant = suivant;
    while (courant != null) {
      if (estLeMemeQue(courant)) {
        throw new RegleMetierException(CHAINE_NIVEAUX_EN_BOUCLE,
            "La chaîne des niveaux suivants ne peut pas revenir au niveau " + code + ".");
      }
      courant = courant.getNiveauSuivant();
    }
    this.niveauSuivant = suivant;
  }

  /**
   * Compare par identifiant, en passant par {@code getId()} : le niveau suivant peut être un proxy
   * Hibernate, dont les champs ne sont pas renseignés.
   */
  private boolean estLeMemeQue(Niveau autre) {
    if (autre == this) {
      return true;
    }
    Long id = getId();
    return id != null && id.equals(autre.getId());
  }

  public String getCode() {
    return code;
  }

  public int getNumero() {
    return numero;
  }

  public String getLibelle() {
    return libelle;
  }

  public boolean isDiplomant() {
    return diplomant;
  }

  public Cycle getCycle() {
    return cycle;
  }

  /** Niveau suivant dans le parcours ; {@code null} pour une sortie de parcours. */
  public Niveau getNiveauSuivant() {
    return niveauSuivant;
  }
}
