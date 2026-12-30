package com.delibera.importation.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Cellule de l'aperçu corrigée par le gestionnaire avant la validation (décision 0049). Elle vit
 * avec le contenu du fichier : effacée à la validation, supprimée avec l'aperçu expiré.
 */
@Entity
@Table(name = "import_correction")
public class CorrectionImport extends EntiteEcole {

  /** Longueur maximale d'une valeur corrigée. */
  public static final int VALEUR_MAX = 1000;

  @Column(name = "import_fichier_id", nullable = false, updatable = false)
  private Long importId;

  @Column(nullable = false, updatable = false)
  private int ligne;

  @Column(nullable = false, updatable = false)
  private int colonne;

  @Column(nullable = false, length = VALEUR_MAX)
  private String valeur;

  protected CorrectionImport() {}

  /**
   * @param ligne numéro de la ligne dans le fichier (2 : première ligne de données)
   * @param colonne position de la colonne dans le fichier, à partir de 0
   */
  public CorrectionImport(Long importId, int ligne, int colonne, String valeur) {
    this.importId = Objects.requireNonNull(importId);
    this.ligne = ligne;
    this.colonne = colonne;
    this.valeur = Objects.requireNonNull(valeur);
  }

  public void remplacer(String nouvelle) {
    this.valeur = Objects.requireNonNull(nouvelle);
  }

  public Long getImportId() {
    return importId;
  }

  public int getLigne() {
    return ligne;
  }

  public int getColonne() {
    return colonne;
  }

  public String getValeur() {
    return valeur;
  }
}
