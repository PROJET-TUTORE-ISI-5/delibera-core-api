package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Unité d'enseignement du catalogue de l'école (BF03). Ses liens annuels (niveau, semestre,
 * filières) passent par la maquette.
 */
@Entity
@Table(name = "ue")
public class UE extends EntiteEcole {

  @Column(name = "code_ue", nullable = false, length = 20)
  private String codeUE;

  @Column(nullable = false, length = 150)
  private String libelle;

  /** Réservé à JPA. */
  protected UE() {}

  public UE(String codeUE, String libelle) {
    modifier(codeUE, libelle);
  }

  /** Remplace le code et le libellé. */
  public void modifier(String codeUE, String libelle) {
    this.codeUE = Objects.requireNonNull(codeUE, "codeUE");
    this.libelle = Objects.requireNonNull(libelle, "libelle");
  }

  public String getCodeUE() {
    return codeUE;
  }

  public String getLibelle() {
    return libelle;
  }
}
