package com.delibera.ecole.web;

import com.delibera.ecole.domaine.StatutEcole;
import com.delibera.ecole.service.CodesEcole;
import com.delibera.ecole.service.VuesEcole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** DTO de la console de la plateforme (CU15). Dates en AAAA-MM-JJ, instants en UTC. */
final class EcoleDto {

  private EcoleDto() {}

  @Schema(description = "École cliente")
  record EcoleReponse(
      @Schema(description = "Identifiant", example = "3") Long id,
      @Schema(description = "Code unique sur la plateforme", example = "SJI") String code,
      @Schema(description = "Nom", example = "Institut Saint-Jean Ingénieur") String nom,
      @Schema(description = "Sigle, affiché à côté du nom et en tête des PV", example = "SJI")
          String sigle,
      @Schema(description = "Statut", example = "ACTIVE") StatutEcole statut,
      @Schema(description = "Date d'adhésion, dans le fuseau de l'école",
          example = "2026-09-01") LocalDate dateAdhesion,
      @Schema(description = "Fuseau horaire IANA", example = "Africa/Douala")
          String fuseauHoraire,
      @Schema(description = "Code TOTP exigé à la connexion", example = "true")
          boolean doubleAuthentification,
      @Schema(description = "Comptes de l'école par état : des nombres seulement (BNF13)")
          VuesEcole.Comptes comptes,
      @Schema(description = "Un logo est déposé (décision 0034)", example = "true")
          boolean logo,
      @Schema(description = "Ancien code qui ne peut pas servir d'adresse (« _ », « - » au bord "
          + "ou code réservé) : à corriger une fois par PUT /ecoles/{id}/code (décision 0053)",
          example = "false") boolean codeACorriger) {

    static EcoleReponse de(VuesEcole.EcoleVue e) {
      return new EcoleReponse(e.id(), e.code(), e.nom(), e.sigle(), e.statut(),
          e.dateAdhesion(), e.fuseauHoraire(), e.doubleAuthentification(), e.comptes(),
          e.logo(), !CodesEcole.utilisableEnAdresse(e.code()));
    }
  }

  @Schema(description = "Administrateur de l'école. Adresse libre : un compte est créé et reçoit "
      + "un lien d'activation valable 72 h. Adresse d'un compte d'une autre école : ce compte est "
      + "invité (lien de 7 jours) et garde son identité (décision 0045).")
  record AdministrateurRequete(
      @Schema(description = "Adresse e-mail",
          example = "admin@sji.test")
          @NotBlank(message = "L'adresse e-mail de l'administrateur est obligatoire.")
          @Email(message = "L'adresse e-mail n'est pas valide.")
          @Size(max = 254, message = "L'adresse compte 254 caractères au plus.") String email,
      @Schema(description = "Prénom", example = "Awa")
          @NotBlank(message = "Le prénom de l'administrateur est obligatoire.")
          @Size(max = 100, message = "Le prénom compte 100 caractères au plus.") String prenom,
      @Schema(description = "Nom", example = "Ndongo")
          @NotBlank(message = "Le nom de l'administrateur est obligatoire.")
          @Size(max = 100, message = "Le nom compte 100 caractères au plus.") String nom) {}

  @Schema(description = "Création d'une école et de son premier administrateur")
  record CreerEcoleRequete(
      @Schema(description = "Code unique, mis en majuscules : de 2 à 20 lettres, chiffres ou "
          + "« - », sans « - » au bord ; il donne l'adresse <code>.delibera.space. Codes "
          + "réservés : WWW, API, UI, APP, ADMIN, MAIL (décision 0053)", example = "SJI")
          @NotBlank(message = "Le code est obligatoire.")
          @Pattern(regexp = CodesEcole.FORMAT, message = "Le code compte de 2 à 20 lettres, "
              + "chiffres ou « - », sans « - » au début ni à la fin.") String code,
      @Schema(description = "Nom", example = "Institut Saint-Jean Ingénieur")
          @NotBlank(message = "Le nom est obligatoire.")
          @Size(max = 150, message = "Le nom compte 150 caractères au plus.") String nom,
      @Schema(description = "Sigle, de 2 à 12 caractères", example = "SJI")
          @NotBlank(message = "Le sigle est obligatoire.")
          @Size(min = 2, max = 12, message = "Le sigle compte de 2 à 12 caractères.")
          String sigle,
      @Schema(description = "Fuseau horaire IANA ; absent : Africa/Douala", nullable = true,
          example = "Africa/Douala")
          @Size(max = 64, message = "Le fuseau compte 64 caractères au plus.")
          String fuseauHoraire,
      @Schema(description = "Exiger le code TOTP à la connexion", example = "true")
          boolean doubleAuthentification,
      @Schema(description = "Premier administrateur de l'école")
          @NotNull(message = "L'administrateur de l'école est obligatoire.")
          @Valid AdministrateurRequete administrateur) {}

  @Schema(description = "Correction d'un ancien code d'école (décision 0053)")
  record CorrigerCodeRequete(
      @Schema(description = "Nouveau code, mis en majuscules", example = "SJI-DLA")
          @NotBlank(message = "Le code est obligatoire.")
          @Pattern(regexp = CodesEcole.FORMAT, message = "Le code compte de 2 à 20 lettres, "
              + "chiffres ou « - », sans « - » au début ni à la fin.") String code) {}

  @Schema(description = "Modification d'une école ; un champ absent ne change pas. Le code, le "
      + "sigle et la date d'adhésion ne se modifient pas ici.")
  record ModifierEcoleRequete(
      @Schema(description = "Nom", nullable = true, example = "Institut Saint-Jean")
          @Size(min = 1, max = 150, message = "Le nom compte de 1 à 150 caractères.")
          String nom,
      @Schema(description = "Fuseau horaire IANA", nullable = true, example = "Africa/Douala")
          @Size(min = 1, max = 64, message = "Le fuseau compte de 1 à 64 caractères.")
          String fuseauHoraire,
      @Schema(description = "Exiger le code TOTP à la connexion", nullable = true,
          example = "true") Boolean doubleAuthentification) {}

  @Schema(description = "Suspension d'une école")
  record SuspensionRequete(
      @Schema(description = "Motif, inscrit au journal d'audit", example = "Contrat échu")
          @Size(max = 500, message = "Le motif compte 500 caractères au plus.")
          String motif) {}
}
