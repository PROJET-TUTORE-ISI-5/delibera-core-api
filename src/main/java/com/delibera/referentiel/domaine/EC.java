package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Élément constitutif du catalogue de l'école (BF03). Il n'a ni niveau ni spécialité figés : ses
 * liens annuels passent par la maquette.
 */
@Entity
@Table(name = "ec")
public class EC extends EntiteEcole {

  @Column(name = "code_ec", nullable = false, length = 20)
  private String codeEC;

  @Column(nullable = false, length = 150)
  private String libelle;

  /** Réservé à JPA. */
  protected EC() {}

  public EC(String codeEC, String libelle) {
    modifier(codeEC, libelle);
  }

  /** Remplace le code et le libellé. */
  public void modifier(String codeEC, String libelle) {
    this.codeEC = Objects.requireNonNull(codeEC, "codeEC");
    this.libelle = Objects.requireNonNull(libelle, "libelle");
  }

  public String getCodeEC() {
    return codeEC;
  }

  public String getLibelle() {
    return libelle;
  }
}
