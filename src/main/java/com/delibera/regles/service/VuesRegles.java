package com.delibera.regles.service;

import com.delibera.commun.entite.EntiteBase;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.UE;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.OperateurComparaison;
import com.delibera.regles.domaine.OperateurLogique;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.PorteeParametres;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.domaine.TraitementAbsence;
import com.delibera.regles.domaine.VariableRegle;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vues et données des règles de passage et des paramètres (CU02, CU13) échangées entre les
 * services et les routes. Construites dans la transaction du service : aucune entité ne sort du
 * module.
 */
public final class VuesRegles {

  private VuesRegles() {}

  /** Objet du référentiel cité par une règle ou un jeu de paramètres. */
  @Schema(description = "Objet du référentiel cité par une règle ou un jeu de paramètres")
  public record Reference(
      @Schema(example = "151") Long id,
      @Schema(example = "ING3") String code,
      @Schema(example = "Ing 3") String libelle) {

    static Reference de(EntiteBase entite) {
      return switch (entite) {
        case null -> null;
        case Niveau n -> new Reference(n.getId(), n.getCode(), n.getLibelle());
        case Cycle c -> new Reference(c.getId(), c.getCode(), c.getLibelle());
        case Filiere f -> new Reference(f.getId(), f.getCode(), f.getLibelle());
        case Specialite s -> new Reference(s.getId(), s.getCode(), s.getLibelle());
        case UE u -> new Reference(u.getId(), u.getCodeUE(), u.getLibelle());
        case AnneeAcademique a -> new Reference(a.getId(), a.getCode(), a.getCode());
        default -> throw new IllegalArgumentException(entite.getClass().getName());
      };
    }
  }

  @Schema(description = "Condition d'une règle de passage")
  public record ConditionVue(
      @Schema(example = "1201") Long id,
      @Schema(description = "Ordre d'affichage et d'évaluation", example = "1") int ordre,
      @Schema(example = "CREDITS_ANNUELS") VariableRegle variable,
      @Schema(example = "SUP_EGAL") OperateurComparaison operateur,
      @Schema(example = "50") BigDecimal valeur,
      @Schema(description = "Le jury peut délibérer sur l'échec", example = "true")
          boolean derogeable,
      @Schema(description = "Seuil limite d'une condition dérogeable ; null : aucune marge",
          example = "47") BigDecimal seuilLimite,
      @Schema(description = "Niveau visé par DETTE_NIVEAU") Reference niveau,
      @Schema(description = "UE visée par UE_VALIDEE") Reference ue) {

    public static ConditionVue de(ConditionRegle c) {
      return new ConditionVue(c.getId(), c.getOrdre(), c.getVariable(), c.getOperateur(),
          c.getValeur(), c.isDerogeable(), c.getSeuilLimite(), Reference.de(c.getNiveau()),
          Reference.de(c.getUe()));
    }
  }

  @Schema(description = "Version d'une règle de passage")
  public record ReglePassageVue(
      @Schema(example = "1101") Long id,
      @Schema(description = "Code de la règle, commun à ses versions", example = "ING-N3-N4")
          String code,
      @Schema(example = "Passage d'Ing 3 en Ing 4") String libelle,
      @Schema(example = "2") int version,
      @Schema(example = "ACTIVE") StatutVersion statut,
      @Schema(description = "La version se modifie sur place (brouillon) ; sinon, toute "
          + "modification passe par une nouvelle version", example = "false") boolean modifiable,
      @Schema(example = "2026-10-01") LocalDate dateEffet,
      @Schema(description = "Date de l'activation, en UTC ; null pour un brouillon")
          LocalDateTime dateActivation,
      @Schema(example = "ET") OperateurLogique combinaison,
      @Schema(description = "Niveau de départ") Reference niveau,
      @Schema(description = "Niveau suivant du référentiel ; null en fin de parcours")
          Reference niveauArrivee,
      Reference filiere,
      Reference specialite,
      List<ConditionVue> conditions,
      @Schema(description = "Délibérations qui ont figé cette version", example = "0")
          int deliberations) {

    static ReglePassageVue de(ReglePassage r, int deliberations) {
      return new ReglePassageVue(r.getId(), r.getCode(), r.getLibelle(), r.getVersion(),
          r.getStatut(), r.estModifiable(), r.getDateEffet(), r.getDateActivation(),
          r.getCombinaison(), Reference.de(r.getNiveau()),
          Reference.de(r.getNiveau().getNiveauSuivant()), Reference.de(r.getFiliere()),
          Reference.de(r.getSpecialite()),
          r.getConditions().stream().map(ConditionVue::de).toList(), deliberations);
    }
  }

  @Schema(description = "Version d'un jeu de paramètres de délibération")
  public record JeuParametresVue(
      @Schema(example = "1301") Long id,
      @Schema(example = "1") int version,
      @Schema(example = "ACTIVE") StatutVersion statut,
      @Schema(description = "Le jeu se modifie sur place : brouillon, ou jeu actif qu'aucune "
          + "délibération n'a figé", example = "true") boolean modifiable,
      @Schema(description = "Date de l'activation, en UTC ; null pour un brouillon")
          LocalDateTime dateActivation,
      Reference annee,
      @Schema(example = "CYCLE") PorteeParametres portee,
      Reference cycle,
      Reference niveau,
      @Schema(description = "Niveaux auxquels ce jeu s'applique, aucun jeu plus précis ne les "
          + "couvrant (A2) ; vide hors version active") List<Reference> niveauxAppliques,
      @Schema(description = "Délibérations qui ont figé cette version", example = "0")
          int deliberations,
      @Schema(example = "60") int creditsAnnee,
      @Schema(example = "12") BigDecimal noteValidation,
      @Schema(example = "5") BigDecimal noteEliminatoire,
      @Schema(example = "true") boolean capitalisationEC,
      @Schema(example = "REMPLACE_SN") ModeRattrapage modeRattrapage,
      @Schema(example = "PONDEREE_PAR_CREDITS") ModeMoyenne modeMoyenne,
      @Schema(example = "MOYENNE") CombinaisonCC combinaisonCC,
      @Schema(example = "ZERO") TraitementAbsence traitementAbsence,
      @Schema(example = "5") int delaiReclamationJours,
      @Schema(example = "3") int historiqueAnnees,
      @Schema(description = "Crédits réputés acquis ajoutés au cumul : niveaux d'avant l'année "
          + "précédente et EC non repris d'un redoublant (décision 0040)", example = "false")
          boolean presumerCreditsAnterieurs,
      @Schema(description = "Au premier niveau de sa filière, tous les niveaux précédents du "
          + "cycle sont réputés acquis (décision 0042)", example = "false")
          boolean presumerTroncCommun) {

    static JeuParametresVue de(ParametreDeliberation j, List<Niveau> appliques, int deliberations,
        boolean figee) {
      return new JeuParametresVue(j.getId(), j.getVersion(), j.getStatut(),
          j.estModifiable(figee), j.getDateActivation(), Reference.de(j.getAnnee()),
          j.getPortee(), Reference.de(j.getCycle()), Reference.de(j.getNiveau()),
          appliques.stream().map(Reference::de).toList(), deliberations, j.getCreditsAnnee(),
          j.getNoteValidation(), j.getNoteEliminatoire(), j.isCapitalisationEC(),
          j.getModeRattrapage(), j.getModeMoyenne(), j.getCombinaisonCC(),
          j.getTraitementAbsence(), j.getDelaiReclamationJours(), j.getHistoriqueAnnees(),
          j.isPresumerCreditsAnterieurs(), j.isPresumerTroncCommun());
    }
  }

  // --- Données reçues ---

  @Schema(description = "Condition voulue")
  public record DonneesCondition(
      @Schema(description = "Rang voulu ; les conditions sont renumérotées 1, 2, 3…",
          example = "1") @NotNull(message = "L'ordre est obligatoire.")
          @Positive(message = "L'ordre est positif.") Integer ordre,
      @Schema(example = "CREDITS_ANNUELS") @NotNull(message = "Choisissez la variable.")
          VariableRegle variable,
      @Schema(example = "SUP_EGAL") @NotNull(message = "Choisissez l'opérateur.")
          OperateurComparaison operateur,
      @Schema(description = "Pour UE_VALIDEE : 1 (validée) ou 0", example = "50")
          @NotNull(message = "Saisissez la valeur.")
          @DecimalMin(value = "0", message = "La valeur est positive ou nulle.")
          @Digits(integer = 5, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal valeur,
      @Schema(example = "true") boolean derogeable,
      @Schema(description = "Seulement pour une condition dérogeable", example = "47")
          @DecimalMin(value = "0", message = "Le seuil limite est positif ou nul.")
          @Digits(integer = 5, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal seuilLimite,
      @Schema(description = "Niveau visé, pour DETTE_NIVEAU seulement", example = "151")
          Long niveauId,
      @Schema(description = "UE visée, pour UE_VALIDEE seulement", example = "301")
          Long ueId) {}

  @Schema(description = "Règle de passage à créer, ou brouillon à remplacer")
  public record DonneesRegle(
      @Schema(description = "Commun à toutes les versions ; mis en majuscules",
          example = "ING-N3-N4") @NotBlank(message = "Le code est obligatoire.")
          @Pattern(regexp = "[A-Za-z0-9_-]{2,30}",
              message = "De 2 à 30 lettres, chiffres, tirets ou soulignés.") String code,
      @Schema(example = "Passage d'Ing 3 en Ing 4")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.") String libelle,
      @Schema(description = "Niveau de départ", example = "151")
          @NotNull(message = "Le niveau de départ est obligatoire.") Long niveauId,
      @Schema(description = "Filière à laquelle la règle se limite", example = "101")
          Long filiereId,
      @Schema(description = "Spécialité, de la filière, à laquelle la règle se limite")
          Long specialiteId,
      @Schema(example = "2026-10-01") @NotNull(message = "La date d'effet est obligatoire.")
          LocalDate dateEffet,
      @Schema(example = "ET") @NotNull(message = "Choisissez ET ou OU.")
          OperateurLogique combinaison,
      @NotNull(message = "Les conditions sont obligatoires.")
          List<@NotNull @Valid DonneesCondition> conditions) {}

  @Schema(description = "Contenu d'une nouvelle version : le code et la portée ne changent pas")
  public record DonneesVersionRegle(
      @Schema(example = "Passage d'Ing 3 en Ing 4")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 150, message = "Le libellé compte au plus 150 caractères.") String libelle,
      @Schema(example = "2027-10-01") @NotNull(message = "La date d'effet est obligatoire.")
          LocalDate dateEffet,
      @Schema(example = "ET") @NotNull(message = "Choisissez ET ou OU.")
          OperateurLogique combinaison,
      @NotNull(message = "Les conditions sont obligatoires.")
          List<@NotNull @Valid DonneesCondition> conditions) {}

  @Schema(description = "Réglages d'un jeu de paramètres ; aucune valeur par défaut")
  public record DonneesReglages(
      @Schema(example = "60") @NotNull(message = "Les crédits d'une année sont obligatoires.")
          @Positive(message = "Les crédits d'une année sont positifs.") Integer creditsAnnee,
      @Schema(example = "12") @NotNull(message = "La note de validation est obligatoire.")
          @DecimalMin(value = "0", message = "Note entre 0 et 20.")
          @DecimalMax(value = "20", message = "Note entre 0 et 20.")
          @Digits(integer = 2, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal noteValidation,
      @Schema(example = "5") @NotNull(message = "La note éliminatoire est obligatoire.")
          @DecimalMin(value = "0", message = "Note entre 0 et 20.")
          @DecimalMax(value = "20", message = "Note entre 0 et 20.")
          @Digits(integer = 2, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal noteEliminatoire,
      @Schema(example = "true") @NotNull(message = "Indiquez la capitalisation des EC.")
          Boolean capitalisationEC,
      @Schema(example = "REMPLACE_SN") @NotNull(message = "Choisissez le mode de rattrapage.")
          ModeRattrapage modeRattrapage,
      @Schema(example = "PONDEREE_PAR_CREDITS")
          @NotNull(message = "Choisissez le mode de moyenne.") ModeMoyenne modeMoyenne,
      @Schema(example = "MOYENNE")
          @NotNull(message = "Choisissez la combinaison des contrôles continus.")
          CombinaisonCC combinaisonCC,
      @Schema(example = "ZERO") @NotNull(message = "Choisissez le traitement des absences.")
          TraitementAbsence traitementAbsence,
      @Schema(example = "5") @NotNull(message = "Le délai de réclamation est obligatoire.")
          @PositiveOrZero(message = "Le délai est positif ou nul.")
          Integer delaiReclamationJours,
      @Schema(example = "3") @NotNull(message = "La profondeur d'historique est obligatoire.")
          @PositiveOrZero(message = "La profondeur est positive ou nulle.")
          Integer historiqueAnnees,
      @Schema(description = "Crédits réputés acquis ajoutés au cumul (décision 0040) ; absent "
          + "vaut non", example = "false") Boolean presumerCreditsAnterieurs,
      @Schema(description = "Niveaux précédents réputés acquis à l'entrée d'une filière "
          + "(décision 0042) ; absent vaut non", example = "false") Boolean presumerTroncCommun) {

    Reglages reglages() {
      return new Reglages(creditsAnnee, noteValidation, noteEliminatoire, capitalisationEC,
          modeRattrapage, modeMoyenne, combinaisonCC, traitementAbsence, delaiReclamationJours,
          historiqueAnnees, Boolean.TRUE.equals(presumerCreditsAnterieurs),
          Boolean.TRUE.equals(presumerTroncCommun));
    }
  }

  @Schema(description = "Jeu de paramètres à créer ou à modifier ; l'année et la portée ne "
      + "changent plus après la création")
  public record DonneesParametres(
      @Schema(example = "51") @NotNull(message = "L'année est obligatoire.") Long anneeId,
      @Schema(example = "CYCLE") @NotNull(message = "Choisissez le type de portée.")
          PorteeParametres portee,
      @Schema(description = "Pour la portée CYCLE seulement", example = "11") Long cycleId,
      @Schema(description = "Pour la portée NIVEAU seulement") Long niveauId,
      @Schema(example = "60") @NotNull(message = "Les crédits d'une année sont obligatoires.")
          @Positive(message = "Les crédits d'une année sont positifs.") Integer creditsAnnee,
      @Schema(example = "12") @NotNull(message = "La note de validation est obligatoire.")
          @DecimalMin(value = "0", message = "Note entre 0 et 20.")
          @DecimalMax(value = "20", message = "Note entre 0 et 20.")
          @Digits(integer = 2, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal noteValidation,
      @Schema(example = "5") @NotNull(message = "La note éliminatoire est obligatoire.")
          @DecimalMin(value = "0", message = "Note entre 0 et 20.")
          @DecimalMax(value = "20", message = "Note entre 0 et 20.")
          @Digits(integer = 2, fraction = 2, message = "Deux décimales au plus.")
          BigDecimal noteEliminatoire,
      @Schema(example = "true") @NotNull(message = "Indiquez la capitalisation des EC.")
          Boolean capitalisationEC,
      @Schema(example = "REMPLACE_SN") @NotNull(message = "Choisissez le mode de rattrapage.")
          ModeRattrapage modeRattrapage,
      @Schema(example = "PONDEREE_PAR_CREDITS")
          @NotNull(message = "Choisissez le mode de moyenne.") ModeMoyenne modeMoyenne,
      @Schema(example = "MOYENNE")
          @NotNull(message = "Choisissez la combinaison des contrôles continus.")
          CombinaisonCC combinaisonCC,
      @Schema(example = "ZERO") @NotNull(message = "Choisissez le traitement des absences.")
          TraitementAbsence traitementAbsence,
      @Schema(example = "5") @NotNull(message = "Le délai de réclamation est obligatoire.")
          @PositiveOrZero(message = "Le délai est positif ou nul.")
          Integer delaiReclamationJours,
      @Schema(example = "3") @NotNull(message = "La profondeur d'historique est obligatoire.")
          @PositiveOrZero(message = "La profondeur est positive ou nulle.")
          Integer historiqueAnnees,
      @Schema(description = "Crédits réputés acquis ajoutés au cumul (décision 0040) ; absent "
          + "vaut non", example = "false") Boolean presumerCreditsAnterieurs,
      @Schema(description = "Niveaux précédents réputés acquis à l'entrée d'une filière "
          + "(décision 0042) ; absent vaut non", example = "false") Boolean presumerTroncCommun) {

    Reglages reglages() {
      return new Reglages(creditsAnnee, noteValidation, noteEliminatoire, capitalisationEC,
          modeRattrapage, modeMoyenne, combinaisonCC, traitementAbsence, delaiReclamationJours,
          historiqueAnnees, Boolean.TRUE.equals(presumerCreditsAnterieurs),
          Boolean.TRUE.equals(presumerTroncCommun));
    }
  }
}
