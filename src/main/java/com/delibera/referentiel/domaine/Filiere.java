package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Filière d'un cycle, par exemple ISI ou Tronc commun (BF02). Elle couvre un ou plusieurs niveaux
 * de son cycle : à SJI, le Tronc commun couvre Ing 1 et Ing 2, ISI couvre Ing 3 à Ing 5.
 */
@Entity
@Table(name = "filiere")
public class Filiere extends EntiteEcole {

  public static final String NIVEAU_HORS_CYCLE = "NIVEAU_HORS_CYCLE";
  public static final String NIVEAUX_OBLIGATOIRES = "NIVEAUX_OBLIGATOIRES";

  @Column(nullable = false, length = 20)
  private String code;

  @Column(nullable = false, length = 150)
  private String libelle;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "cycle_id", nullable = false, updatable = false)
  private Cycle cycle;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "filiere_niveau", joinColumns = @JoinColumn(name = "filiere_id"),
      inverseJoinColumns = @JoinColumn(name = "niveau_id"))
  private Set<Niveau> niveaux = new LinkedHashSet<>();

  /** Réservé à JPA. */
  protected Filiere() {}

  public Filiere(String code, String libelle, Cycle cycle, Collection<Niveau> niveaux) {
    this.cycle = Objects.requireNonNull(cycle, "cycle");
    modifier(code, libelle);
    couvrir(niveaux);
  }

  /** Remplace le code et le libellé ; le cycle ne change pas. */
  public void modifier(String code, String libelle) {
    this.code = Objects.requireNonNull(code, "code");
    this.libelle = Objects.requireNonNull(libelle, "libelle");
  }

  /**
   * Remplace les niveaux couverts.
   *
   * @throws RegleMetierException {@code NIVEAUX_OBLIGATOIRES} sans niveau,
   *     {@code NIVEAU_HORS_CYCLE} pour un niveau d'un autre cycle (OCL Filiere)
   */
  public void couvrir(Collection<Niveau> nouveaux) {
    if (nouveaux == null || nouveaux.isEmpty()) {
      throw new RegleMetierException(NIVEAUX_OBLIGATOIRES,
          "Une filière couvre au moins un niveau.");
    }
    for (Niveau niveau : nouveaux) {
      if (!Entites.meme(niveau.getCycle(), cycle)) {
        throw new RegleMetierException(NIVEAU_HORS_CYCLE, "Le niveau " + niveau.getCode()
            + " n'appartient pas au cycle " + cycle.getCode() + " de la filière.");
      }
    }
    niveaux.clear();
    niveaux.addAll(nouveaux);
  }

  /** La filière couvre ce niveau. */
  public boolean couvre(Niveau niveau) {
    return niveau != null && niveaux.stream()
        .anyMatch(n -> Entites.meme(n, niveau));
  }

  public String getCode() {
    return code;
  }

  public String getLibelle() {
    return libelle;
  }

  public Cycle getCycle() {
    return cycle;
  }

  public Set<Niveau> getNiveaux() {
    return Collections.unmodifiableSet(niveaux);
  }
}
