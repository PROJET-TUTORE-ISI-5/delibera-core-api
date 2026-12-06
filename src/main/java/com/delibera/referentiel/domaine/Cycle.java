package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Cycle de formation d'une école, par exemple Licence, Master ou Ingénieur (BF02, CU01).
 *
 * <p>Il regroupe des filières et s'étend sur des niveaux. Son code est unique dans l'école et sert
 * de clé aux fichiers d'import.
 */
@Entity
@Table(name = "cycle")
public class Cycle extends EntiteEcole {

  @Column(nullable = false, length = 20)
  private String code;

  @Column(nullable = false, length = 150)
  private String libelle;

  /** Réservé à JPA. */
  protected Cycle() {}

  public Cycle(String code, String libelle) {
    modifier(code, libelle);
  }

  /** Remplace le code et le libellé. */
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
}
