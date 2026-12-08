package com.delibera.referentiel.domaine;

import com.delibera.commun.entite.EntiteEcole;
import com.delibera.commun.erreur.RegleMetierException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Programmation d'une UE pour une année (BF03) : niveau, semestre, filières et éventuelles
 * spécialités, caractère obligatoire, enseignements. Elle est propre à son année : la modifier ne
 * touche jamais les années passées, et une année clôturée ou archivée ne change plus.
 *
 * <p>Ses crédits ne sont pas stockés : c'est la somme des crédits de ses enseignements.
 */
@Entity
@Table(name = "maquette_ue")
public class MaquetteUE extends EntiteEcole {

  public static final String FILIERES_OBLIGATOIRES = "FILIERES_OBLIGATOIRES";
  public static final String ENSEIGNEMENTS_OBLIGATOIRES = "ENSEIGNEMENTS_OBLIGATOIRES";
  public static final String EC_EN_DOUBLE = "EC_EN_DOUBLE";

  /** Enseignement voulu : un EC, ses crédits et ses types d'évaluation. */
  public record DefinitionEnseignement(EC ec, int credits, List<DefinitionTypeEvaluation> types) {}

  /** Type d'évaluation voulu. */
  public record DefinitionTypeEvaluation(NatureEvaluation nature, String libelle,
      BigDecimal pourcentage) {}

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "ue_id", nullable = false)
  private UE ue;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "niveau_id", nullable = false)
  private Niveau niveau;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "semestre_id", nullable = false)
  private Semestre semestre;

  @Column(nullable = false)
  private boolean obligatoire;

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "maquette_ue_filiere", joinColumns = @JoinColumn(name = "maquette_ue_id"),
      inverseJoinColumns = @JoinColumn(name = "filiere_id"))
  private Set<Filiere> filieres = new LinkedHashSet<>();

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(name = "maquette_ue_specialite",
      joinColumns = @JoinColumn(name = "maquette_ue_id"),
      inverseJoinColumns = @JoinColumn(name = "specialite_id"))
  private Set<Specialite> specialites = new LinkedHashSet<>();

  @OneToMany(mappedBy = "maquetteUE", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("id")
  private List<Enseignement> enseignements = new ArrayList<>();

  /** Réservé à JPA. */
  protected MaquetteUE() {}

  public MaquetteUE(UE ue, Niveau niveau, Semestre semestre, boolean obligatoire,
      Collection<Filiere> filieres, Collection<Specialite> specialites,
      List<DefinitionEnseignement> enseignements) {
    definir(ue, niveau, semestre, obligatoire, filieres, specialites, enseignements);
  }

  /**
   * Remplace toute la maquette. Un enseignement du même EC est conservé et mis à jour, pour garder
   * son identifiant et ceux de ses types d'évaluation.
   *
   * @throws RegleMetierException {@code ANNEE_NON_MODIFIABLE}, {@code FILIERES_OBLIGATOIRES},
   *     {@code FILIERE_NE_COUVRE_PAS_NIVEAU}, {@code SPECIALITE_HORS_FILIERE},
   *     {@code ENSEIGNEMENTS_OBLIGATOIRES}, {@code EC_EN_DOUBLE}, ou une erreur d'enseignement
   */
  public void definir(UE ue, Niveau niveau, Semestre semestre, boolean obligatoire,
      Collection<Filiere> nouvellesFilieres, Collection<Specialite> nouvellesSpecialites,
      List<DefinitionEnseignement> definitions) {
    if (this.semestre != null) {
      this.semestre.getAnneeAcademique().exigerModifiable();
    }
    semestre.getAnneeAcademique().exigerModifiable();
    Objects.requireNonNull(ue, "ue");
    Objects.requireNonNull(niveau, "niveau");
    exigerFilieres(niveau, nouvellesFilieres, nouvellesSpecialites);
    exigerEnseignements(definitions);
    this.ue = ue;
    this.niveau = niveau;
    this.semestre = semestre;
    this.obligatoire = obligatoire;
    filieres.clear();
    filieres.addAll(nouvellesFilieres);
    specialites.clear();
    if (nouvellesSpecialites != null) {
      specialites.addAll(nouvellesSpecialites);
    }
    List<Enseignement> voulus = new ArrayList<>();
    for (DefinitionEnseignement definition : definitions) {
      Enseignement enseignement = enseignements.stream()
          .filter(e -> Entites.meme(e.getEc(), definition.ec()))
          .findFirst()
          .orElseGet(() -> new Enseignement(this, definition.ec()));
      enseignement.definir(definition.credits(), definition.types());
      voulus.add(enseignement);
    }
    enseignements.retainAll(voulus);
    voulus.stream().filter(e -> !enseignements.contains(e)).forEach(enseignements::add);
  }

  private static void exigerFilieres(Niveau niveau, Collection<Filiere> filieres,
      Collection<Specialite> specialites) {
    if (filieres == null || filieres.isEmpty()) {
      throw new RegleMetierException(FILIERES_OBLIGATOIRES,
          "Une UE de la maquette s'adresse à au moins une filière.");
    }
    for (Filiere filiere : filieres) {
      if (!filiere.couvre(niveau)) {
        throw new RegleMetierException(Classe.FILIERE_NE_COUVRE_PAS_NIVEAU, "La filière "
            + filiere.getCode() + " ne couvre pas le niveau " + niveau.getCode() + ".");
      }
    }
    if (specialites != null) {
      for (Specialite specialite : specialites) {
        if (filieres.stream().noneMatch(f -> Entites.meme(f, specialite.getFiliere()))) {
          throw new RegleMetierException(Classe.SPECIALITE_HORS_FILIERE, "La spécialité "
              + specialite.getCode() + " n'appartient à aucune filière de cette UE.");
        }
      }
    }
  }

  private static void exigerEnseignements(List<DefinitionEnseignement> definitions) {
    if (definitions == null || definitions.isEmpty()) {
      throw new RegleMetierException(ENSEIGNEMENTS_OBLIGATOIRES,
          "Une UE de la maquette comporte au moins un enseignement.");
    }
    for (int i = 0; i < definitions.size(); i++) {
      DefinitionEnseignement definition = definitions.get(i);
      boolean dejaVu = definitions.subList(0, i).stream()
          .anyMatch(d -> Entites.meme(d.ec(), definition.ec()));
      if (dejaVu) {
        throw new RegleMetierException(EC_EN_DOUBLE, "L'EC " + definition.ec().getCodeEC()
            + " figure deux fois dans cette UE.");
      }
    }
  }

  /** Somme des crédits de ses enseignements ; non stockée. */
  public int getCredits() {
    return enseignements.stream().mapToInt(Enseignement::getCredits).sum();
  }

  /**
   * L'UE est ouverte à un étudiant de cette filière et de cette spécialité éventuelle : la filière
   * est visée et, si la maquette se limite à des spécialités de cette filière, la spécialité en
   * fait partie.
   */
  public boolean estOuverteA(Filiere filiere, Specialite specialite) {
    if (filiere == null || filieres.stream()
        .noneMatch(f -> Entites.meme(f, filiere))) {
      return false;
    }
    List<Specialite> limites = specialites.stream()
        .filter(s -> Entites.meme(s.getFiliere(), filiere))
        .toList();
    return limites.isEmpty() || (specialite != null
        && limites.stream().anyMatch(s -> Entites.meme(s, specialite)));
  }

  public UE getUe() {
    return ue;
  }

  public Niveau getNiveau() {
    return niveau;
  }

  public Semestre getSemestre() {
    return semestre;
  }

  public boolean isObligatoire() {
    return obligatoire;
  }

  public Set<Filiere> getFilieres() {
    return Collections.unmodifiableSet(filieres);
  }

  public Set<Specialite> getSpecialites() {
    return Collections.unmodifiableSet(specialites);
  }

  public List<Enseignement> getEnseignements() {
    return Collections.unmodifiableList(enseignements);
  }
}
