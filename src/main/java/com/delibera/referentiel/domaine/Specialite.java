package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/** Spécialité d'une filière ; une filière peut n'en avoir aucune (Tronc commun). */
@Entity
@Table(name = "specialite")
public class Specialite extends EntiteEcole {

  @Column(nullable = false, length = 20)
  private String code;

  @Column(nullable = false, length = 150)
  private String libelle;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "filiere_id", nullable = false, updatable = false)
  private Filiere filiere;

  /** Réservé à JPA. */
  protected Specialite() {}

  public Specialite(String code, String libelle, Filiere filiere) {
    this.filiere = Objects.requireNonNull(filiere, "filiere");
    modifier(code, libelle);
  }

  /** Remplace le code et le libellé ; la filière ne change pas. */
  public void modifier(String code, String libelle) {
    this.code = Objects.requireNonNull(code, "code");
    this.libelle = Objects.requireNonNull(libelle, "libelle");
  }

  public String getCode() {
    return code;
  }

  public String getLibelle() {
    return libelle;
  }

  public Filiere getFiliere() {
    return filiere;
  }
}
