package com.delibera.referentiel.service;

import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.SessionEvaluation;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.StatutAnnee;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.referentiel.domaine.TypeSession;
import com.delibera.referentiel.domaine.UE;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Vues et données du référentiel (CU01) échangées entre les services de gestion et les routes.
 * Construites dans la transaction du service : aucune entité ne sort du module.
 */
public final class VuesReferentiel {

  private VuesReferentiel() {}

  /** Objet du référentiel cité par un autre. */
  @Schema(description = "Objet du référentiel cité par un autre")
  public record Reference(
      @Schema(example = "151") Long id,
      @Schema(example = "ING3") String code,
      @Schema(example = "Ing 3") String libelle) {

    static Reference de(Cycle c) {
      return new Reference(c.getId(), c.getCode(), c.getLibelle());
    }

    static Reference de(Niveau n) {
      return new Reference(n.getId(), n.getCode(), n.getLibelle());
    }

    static Reference de(Filiere f) {
      return new Reference(f.getId(), f.getCode(), f.getLibelle());
    }

    static Reference de(Specialite s) {
      return s == null ? null : new Reference(s.getId(), s.getCode(), s.getLibelle());
    }

    static Reference de(UE ue) {
      return new Reference(ue.getId(), ue.getCodeUE(), ue.getLibelle());
    }

    static Reference de(EC ec) {
      return new Reference(ec.getId(), ec.getCodeEC(), ec.getLibelle());
    }
  }

  // --- Années, semestres, sessions ---

  @Schema(description = "Année académique")
  public record AnneeVue(
      @Schema(example = "1") Long id,
      @Schema(example = "2026-2027") String code,
      @Schema(example = "2026-10-01") LocalDate dateDebut,
      @Schema(example = "2027-07-31") LocalDate dateFin,
      @Schema(example = "EN_PREPARATION") StatutAnnee statut) {

    static AnneeVue de(AnneeAcademique a) {
      return new AnneeVue(a.getId(), a.getCode(), a.getDateDebut(), a.getDateFin(),
          a.getStatut());
    }
  }

  @Schema(description = "Semestre d'une année")
  public record SemestreVue(
      @Schema(example = "51") Long id,
      @Schema(example = "1") Long anneeId,
      @Schema(example = "Semestre 5") String libelle,
      @Schema(example = "1") int rang) {

    static SemestreVue de(Semestre s) {
      return new SemestreVue(s.getId(), s.getAnneeAcademique().getId(), s.getLibelle(),
          s.getRang());
    }
  }

  @Schema(description = "Session d'évaluation d'une année")
  public record SessionVue(
      @Schema(example = "51") Long id,
      @Schema(example = "1") Long anneeId,
      @Schema(example = "NORMALE") TypeSession type,
      @Schema(example = "2027-01-15") LocalDate dateDebut,
      @Schema(example = "2027-01-30") LocalDate dateFin) {

    static SessionVue de(SessionEvaluation s) {
      return new SessionVue(s.getId(), s.getAnneeAcademique().getId(), s.getType(),
          s.getDateDebut(), s.getDateFin());
    }
  }

  // --- Filières, spécialités, classes ---

  @Schema(description = "Filière, avec son cycle et les niveaux qu'elle couvre")
  public record FiliereVue(
      @Schema(example = "101") Long id,
      @Schema(example = "ISI") String code,
      @Schema(example = "Ingénierie des systèmes d'information") String libelle,
      Reference cycle,
      List<Reference> niveaux) {

    static FiliereVue de(Filiere f) {
      return new FiliereVue(f.getId(), f.getCode(), f.getLibelle(), Reference.de(f.getCycle()),
          f.getNiveaux().stream()
              .sorted(Comparator.comparingInt(Niveau::getNumero).thenComparing(Niveau::getCode))
              .map(Reference::de).toList());
    }
  }

  @Schema(description = "Spécialité d'une filière")
  public record SpecialiteVue(
      @Schema(example = "151") Long id,
      @Schema(example = "ISI-GL") String code,
      @Schema(example = "Génie logiciel") String libelle,
      Reference filiere) {

    static SpecialiteVue de(Specialite s) {
      return new SpecialiteVue(s.getId(), s.getCode(), s.getLibelle(),
          Reference.de(s.getFiliere()));
    }
  }

  @Schema(description = "Classe d'une année")
  public record ClasseVue(
      @Schema(example = "201") Long id,
      @Schema(example = "Ing 3 ISI") String libelle,
      @Schema(example = "1") Long anneeId,
      @Schema(example = "2026-2027") String anneeCode,
      Reference niveau,
      Reference filiere,
      @Schema(nullable = true) Reference specialite) {

    static ClasseVue de(Classe c) {
      return new ClasseVue(c.getId(), c.getLibelle(), c.getAnneeAcademique().getId(),
          c.getAnneeAcademique().getCode(), Reference.de(c.getNiveau()),
          Reference.de(c.getFiliere()), Reference.de(c.getSpecialite()));
    }
  }

  @Schema(description = "Classe à créer ou à remplacer")
  public record DonneesClasse(
      @Schema(description = "Année de la classe (non modifiable)", example = "1")
          @NotNull(message = "L'année est obligatoire.") Long anneeId,
      @Schema(example = "Ing 3 ISI") @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.") String libelle,
      @Schema(example = "151") @NotNull(message = "Le niveau est obligatoire.") Long niveauId,
      @Schema(example = "101") @NotNull(message = "La filière est obligatoire.") Long filiereId,
      @Schema(example = "151", nullable = true) Long specialiteId) {}

  // --- Catalogue ---

  @Schema(description = "UE ou EC du catalogue de l'école")
  public record ElementCatalogueVue(
      @Schema(example = "301") Long id,
      @Schema(example = "ISI3101") String code,
      @Schema(example = "Génie logiciel") String libelle) {}

  // --- Maquettes ---

  @Schema(description = "Semestre d'une maquette, avec son année")
  public record SemestreReference(Long id, String libelle, int rang, Long anneeId,
      String anneeCode) {

    static SemestreReference de(Semestre s) {
      return new SemestreReference(s.getId(), s.getLibelle(), s.getRang(),
          s.getAnneeAcademique().getId(), s.getAnneeAcademique().getCode());
    }
  }

  @Schema(description = "UE programmée pour une année : la maquette")
  public record MaquetteVue(
      @Schema(example = "401") Long id,
      Reference ue,
      Reference niveau,
      SemestreReference semestre,
      @Schema(example = "true") boolean obligatoire,
      @Schema(description = "Somme des crédits des enseignements (non stockée)", example = "6")
          int credits,
      List<Reference> filieres,
      @Schema(description = "Spécialités auxquelles l'UE se limite ; vide : toutes")
          List<Reference> specialites,
      List<EnseignementVue> enseignements) {

    static MaquetteVue de(MaquetteUE m) {
      return new MaquetteVue(m.getId(), Reference.de(m.getUe()), Reference.de(m.getNiveau()),
          SemestreReference.de(m.getSemestre()), m.isObligatoire(), m.getCredits(),
          m.getFilieres().stream().map(Reference::de).toList(),
          m.getSpecialites().stream().map(Reference::de).toList(),
          m.getEnseignements().stream().map(EnseignementVue::de).toList());
    }
  }

  @Schema(description = "EC enseigné dans une UE de la maquette")
  public record EnseignementVue(
      @Schema(example = "451") Long id,
      Reference ec,
      @Schema(example = "3") int credits,
      List<TypeEvaluationVue> typesEvaluation) {

    static EnseignementVue de(Enseignement e) {
      return new EnseignementVue(e.getId(), Reference.de(e.getEc()), e.getCredits(),
          e.getTypesEvaluation().stream().map(TypeEvaluationVue::de).toList());
    }
  }

  @Schema(description = "Type d'évaluation d'un enseignement")
  public record TypeEvaluationVue(
      @Schema(example = "501") Long id,
      @Schema(example = "CC") NatureEvaluation nature,
      @Schema(example = "Contrôle continu") String libelle,
      @Schema(description = "Poids dans la note de l'EC", example = "40") BigDecimal pourcentage) {

    static TypeEvaluationVue de(TypeEvaluation t) {
      return new TypeEvaluationVue(t.getId(), t.getNature(), t.getLibelle(), t.getPourcentage());
    }
  }

  @Schema(description = "UE de la maquette à créer ou à remplacer, avec ses enseignements")
  public record DonneesMaquette(
      @Schema(example = "301") @NotNull(message = "L'UE est obligatoire.") Long ueId,
      @Schema(example = "151") @NotNull(message = "Le niveau est obligatoire.") Long niveauId,
      @Schema(description = "Semestre, donc année, de la maquette", example = "51")
          @NotNull(message = "Le semestre est obligatoire.") Long semestreId,
      @Schema(example = "true") boolean obligatoire,
      @Schema(description = "Filières visées (au moins une)", example = "[101]")
          @NotEmpty(message = "Au moins une filière.") List<@NotNull Long> filiereIds,
      @Schema(description = "Spécialités auxquelles l'UE se limite", example = "[]")
          List<@NotNull Long> specialiteIds,
      @NotEmpty(message = "Au moins un enseignement.")
          List<@NotNull @Valid DonneesEnseignement> enseignements) {}

  @Schema(description = "Enseignement voulu : un EC, ses crédits, ses types d'évaluation")
  public record DonneesEnseignement(
      @Schema(example = "351") @NotNull(message = "L'EC est obligatoire.") Long ecId,
      @Schema(example = "3") @Positive(message = "Les crédits sont positifs.") int credits,
      @NotEmpty(message = "Au moins un type d'évaluation.")
          List<@NotNull @Valid DonneesTypeEvaluation> typesEvaluation) {}

  @Schema(description = "Type d'évaluation voulu ; CC, TP et SN totalisent 100 %")
  public record DonneesTypeEvaluation(
      @Schema(example = "CC") @NotNull(message = "La nature est obligatoire.")
          NatureEvaluation nature,
      @Schema(example = "Contrôle continu") @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 100, message = "Le libellé compte au plus 100 caractères.") String libelle,
      @Schema(example = "40") @NotNull(message = "Le pourcentage est obligatoire.")
          @DecimalMin(value = "0", inclusive = false, message = "Pourcentage positif.")
          @DecimalMax(value = "100", message = "Pourcentage de 100 au plus.")
          BigDecimal pourcentage) {}
}
