package com.delibera.securite.web;

import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.CompteCourant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO des routes « Mon compte » ({@code /api/v1/moi}). */
final class MonCompteDto {

  private MonCompteDto() {}

  @Schema(description = "Compte de l'utilisateur connecté : menu du client, « Vos accès » et "
      + "« Mon compte ». Instants en UTC.")
  record MonCompteReponse(
      @Schema(description = "Identifiant du compte", example = "12") Long id,
      @Schema(description = "Prénom", example = "Awa") String prenom,
      @Schema(description = "Nom", example = "Ndongo") String nom,
      @Schema(description = "Adresse e-mail, en minuscules", example = "a.ndongo@ecole.test")
          String email,
      @Schema(description = "Création du compte", example = "2026-09-01T08:00:00Z")
          Instant creeLe,
      @Schema(description = "École du compte ; nulle pour l'administrateur de la plateforme",
          nullable = true) EcoleReponse ecole,
      @Schema(description = "Vrai pour l'administrateur de la plateforme", example = "false")
          boolean administrateurPlateforme,
      @Schema(description = "Rôles valables aujourd'hui (fuseau de l'école), avec leur "
          + "périmètre") List<AffectationReponse> roles,
      @Schema(description = "Codes des permissions accordées par ces rôles, sans tenir compte "
          + "du périmètre : pour afficher le menu. Le serveur contrôle chaque requête.",
          example = "[\"DONNEES_IMPORTER\", \"STATS_CONSULTER\"]") List<String> permissions,
      @Schema(description = "Jurys en cours ; toujours vide tant que le module M7 n'existe pas")
          List<Object> jurys,
      @Schema(description = "Dernier changement du mot de passe", example = "2026-09-02T10:15:00Z",
          nullable = true) Instant motDePasseModifieLe,
      @Schema(description = "État de la double authentification")
          DoubleAuthentificationReponse doubleAuthentification) {

    static MonCompteReponse de(CompteCourant compte) {
      return new MonCompteReponse(compte.id(), compte.prenom(), compte.nom(), compte.email(),
          compte.creeLe(),
          compte.ecole() == null ? null : new EcoleReponse(compte.ecole().id(),
              compte.ecole().nom(), compte.ecole().sigle()),
          compte.administrateurPlateforme(),
          compte.roles().stream().map(AffectationReponse::de).toList(),
          compte.permissions(), compte.jurys(), compte.motDePasseModifieLe(),
          new DoubleAuthentificationReponse(compte.doubleAuthentification().exigee(),
              compte.doubleAuthentification().enregistreeLe()));
    }
  }

  @Schema(description = "École du compte")
  record EcoleReponse(
      @Schema(description = "Identifiant", example = "3") Long id,
      @Schema(description = "Nom", example = "École d'exemple") String nom,
      @Schema(description = "Sigle", example = "EDE") String sigle) {}

  @Schema(description = "Rôle affecté sur un périmètre")
  record AffectationReponse(
      @Schema(description = "Code du rôle", example = "GESTIONNAIRE_ACADEMIQUE") String code,
      @Schema(description = "Libellé du rôle", example = "Gestionnaire académique")
          String libelle,
      @Schema(description = "Périmètre de l'affectation") PerimetreReponse perimetre,
      @Schema(description = "Premier jour de validité", example = "2026-09-01")
          LocalDate dateDebut,
      @Schema(description = "Dernier jour de validité ; nul : sans limite", nullable = true,
          example = "2027-08-31") LocalDate dateFin) {

    static AffectationReponse de(CompteCourant.Affectation affectation) {
      CompteCourant.Perimetre perimetre = affectation.perimetre();
      return new AffectationReponse(affectation.code(), affectation.libelle(),
          new PerimetreReponse(perimetre.type(), perimetre.id(), perimetre.libelle()),
          affectation.dateDebut(), affectation.dateFin());
    }
  }

  @Schema(description = "Périmètre d'une affectation de rôle")
  record PerimetreReponse(
      @Schema(description = "École entière, un cycle ou un niveau", example = "NIVEAU")
          TypePerimetre type,
      @Schema(description = "Identifiant du cycle ou du niveau ; nul pour ECOLE", nullable = true,
          example = "30") Long id,
      @Schema(description = "Nom de l'école, du cycle, ou « niveau · cycle » ; nul si le cycle "
          + "ou le niveau n'existe plus", nullable = true, example = "Niveau 3 · Cycle A")
          String libelle) {}

  @Schema(description = "Double authentification du compte")
  record DoubleAuthentificationReponse(
      @Schema(description = "L'école l'exige (jamais pour l'administrateur de la plateforme)",
          example = "true") boolean exigee,
      @Schema(description = "Confirmation de l'application d'authentification ; nulle sans "
          + "application", nullable = true, example = "2026-09-02T10:20:00Z")
          Instant enregistreeLe) {}
}
