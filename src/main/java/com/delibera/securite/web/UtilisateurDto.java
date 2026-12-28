package com.delibera.securite.web;

import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.CompteVue;
import com.delibera.securite.service.DesignationJury;
import com.delibera.securite.service.StatutCompte;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** DTO de la gestion des utilisateurs (CU12). Instants en UTC, dates en AAAA-MM-JJ. */
final class UtilisateurDto {

  private UtilisateurDto() {}

  @Schema(description = "Compte dans la liste des utilisateurs")
  record UtilisateurResumeReponse(
      @Schema(description = "Identifiant", example = "12") Long id,
      @Schema(description = "Prénom", example = "Awa") String prenom,
      @Schema(description = "Nom", example = "Ndongo") String nom,
      @Schema(description = "Adresse e-mail", example = "a.ndongo@ecole.test") String email,
      @Schema(description = "État du compte", example = "ACTIF") StatutCompte statut,
      @Schema(description = "Dernière connexion réussie", nullable = true,
          example = "2026-12-07T08:00:00Z") Instant derniereConnexion,
      @Schema(description = "Libellés des rôles valables aujourd'hui",
          example = "[\"Gestionnaire académique\"]") List<String> roles,
      @Schema(description = "Compte aussi rattaché à une autre école (décision 0044) : identité "
          + "en lecture seule, retrait de l'école possible", example = "false") boolean partage) {

    static UtilisateurResumeReponse de(CompteVue.Resume compte) {
      return new UtilisateurResumeReponse(compte.id(), compte.prenom(), compte.nom(),
          compte.email(), compte.statut(), compte.derniereConnexion(), compte.roles(),
          compte.partage());
    }
  }

  @Schema(description = "Fiche d'un compte de l'école")
  record FicheUtilisateurReponse(
      @Schema(description = "Identifiant", example = "12") Long id,
      @Schema(description = "Prénom", example = "Awa") String prenom,
      @Schema(description = "Nom", example = "Ndongo") String nom,
      @Schema(description = "Adresse e-mail", example = "a.ndongo@ecole.test") String email,
      @Schema(description = "État du compte", example = "ACTIF") StatutCompte statut,
      @Schema(description = "Création du compte", example = "2026-09-01T08:00:00Z")
          Instant creeLe,
      @Schema(description = "Dernière connexion réussie", nullable = true,
          example = "2026-12-07T08:00:00Z") Instant derniereConnexion,
      @Schema(description = "Échecs consécutifs depuis la dernière connexion réussie",
          example = "0") int nbEchecs,
      @Schema(description = "Fin du verrouillage ; nulle si le compte n'est pas verrouillé",
          nullable = true, example = "2026-12-07T08:15:00Z") Instant verrouilleJusqua,
      @Schema(description = "Sessions ouvertes", example = "1") int sessionsOuvertes,
      @Schema(description = "L'école exige la double authentification", example = "true")
          boolean doubleAuthentificationExigee,
      @Schema(description = "Enregistrement de l'application d'authentification ; nul sans "
          + "application", nullable = true, example = "2026-09-02T10:20:00Z")
          Instant totpEnregistreLe,
      @Schema(description = "Affectations de rôles, échues comprises")
          List<AffectationReponse> affectations,
      @Schema(description = "Jurys où l'utilisateur est désigné, clôturés compris")
          List<DesignationJury> jurys,
      @Schema(description = "Compte aussi rattaché à une autre école (décision 0044) : identité "
          + "en lecture seule, retrait de l'école possible", example = "false") boolean partage) {

    static FicheUtilisateurReponse de(CompteVue.Fiche fiche) {
      return new FicheUtilisateurReponse(fiche.id(), fiche.prenom(), fiche.nom(), fiche.email(),
          fiche.statut(), fiche.creeLe(), fiche.derniereConnexion(), fiche.nbEchecs(),
          fiche.verrouilleJusqua(), fiche.sessionsOuvertes(),
          fiche.doubleAuthentificationExigee(), fiche.totpEnregistreLe(),
          fiche.affectations().stream().map(AffectationReponse::de).toList(), fiche.jurys(),
          fiche.partage());
    }
  }

  @Schema(description = "Affectation d'un rôle sur un périmètre et une période")
  record AffectationReponse(
      @Schema(description = "Identifiant de l'affectation", example = "301") Long id,
      @Schema(description = "Identifiant du rôle", example = "3") Long roleId,
      @Schema(description = "Code du rôle", example = "GESTIONNAIRE_ACADEMIQUE") String roleCode,
      @Schema(description = "Libellé du rôle", example = "Gestionnaire académique")
          String roleLibelle,
      @Schema(description = "Type de périmètre", example = "CYCLE") TypePerimetre typePerimetre,
      @Schema(description = "Cycle ou niveau visé ; nul pour ECOLE", nullable = true,
          example = "20") Long perimetreId,
      @Schema(description = "Nom de l'école, du cycle ou « niveau · cycle » ; nul si le cycle "
          + "ou le niveau n'existe plus", nullable = true, example = "Cycle A")
          String perimetreLibelle,
      @Schema(description = "Premier jour de validité", example = "2026-09-01")
          LocalDate dateDebut,
      @Schema(description = "Dernier jour de validité ; nul : sans limite", nullable = true,
          example = "2027-08-31") LocalDate dateFin,
      @Schema(description = "Vrai si l'affectation vaut aujourd'hui", example = "true")
          boolean valide) {

    static AffectationReponse de(CompteVue.Affectation a) {
      return new AffectationReponse(a.id(), a.roleId(), a.roleCode(), a.roleLibelle(),
          a.typePerimetre(), a.perimetreId(), a.perimetreLibelle(), a.dateDebut(), a.dateFin(),
          a.valide());
    }
  }

  @Schema(description = "Rôle à attribuer, sur un périmètre et une période")
  record AffectationRequete(
      @Schema(description = "Identifiant du rôle (prédéfini ou de l'école)", example = "3")
          @NotNull(message = "Le rôle est obligatoire.") Long roleId,
      @Schema(description = "École entière, un cycle ou un niveau", example = "CYCLE")
          @NotNull(message = "Le type de périmètre est obligatoire.")
          TypePerimetre typePerimetre,
      @Schema(description = "Cycle ou niveau de l'école ; absent pour ECOLE", nullable = true,
          example = "20") Long perimetreId,
      @Schema(description = "Premier jour de validité", example = "2026-09-01")
          @NotNull(message = "La date de début est obligatoire.") LocalDate dateDebut,
      @Schema(description = "Dernier jour de validité ; absent : sans limite", nullable = true,
          example = "2027-08-31") LocalDate dateFin) {

    CompteVue.NouvelleAffectation versService() {
      return new CompteVue.NouvelleAffectation(roleId, typePerimetre, perimetreId, dateDebut,
          dateFin);
    }
  }

  @Schema(description = "Création d'un compte dans l'école ; un lien d'activation (72 h) part "
      + "par e-mail")
  record CreerUtilisateurRequete(
      @Schema(description = "Adresse e-mail, unique sur toute la plateforme",
          example = "a.ndongo@ecole.test")
          @NotBlank(message = "L'adresse e-mail est obligatoire.")
          @Email(message = "L'adresse e-mail n'est pas valide.")
          @Size(max = 254, message = "L'adresse compte 254 caractères au plus.") String email,
      @Schema(description = "Prénom", example = "Awa")
          @NotBlank(message = "Le prénom est obligatoire.")
          @Size(max = 100, message = "Le prénom compte 100 caractères au plus.") String prenom,
      @Schema(description = "Nom", example = "Ndongo")
          @NotBlank(message = "Le nom est obligatoire.")
          @Size(max = 100, message = "Le nom compte 100 caractères au plus.") String nom,
      @Schema(description = "Premières affectations de rôles ; absentes : compte sans rôle")
          List<@Valid AffectationRequete> affectations) {}

  @Schema(description = "Correction de l'identité d'un compte ; un champ absent ne change pas")
  record ModifierUtilisateurRequete(
      @Schema(description = "Adresse e-mail", nullable = true, example = "a.ndongo@ecole.test")
          @Email(message = "L'adresse e-mail n'est pas valide.")
          @Size(max = 254, message = "L'adresse compte 254 caractères au plus.") String email,
      @Schema(description = "Prénom", nullable = true, example = "Awa")
          @Size(min = 1, max = 100, message = "Le prénom compte de 1 à 100 caractères.")
          String prenom,
      @Schema(description = "Nom", nullable = true, example = "Ndongo")
          @Size(min = 1, max = 100, message = "Le nom compte de 1 à 100 caractères.")
          String nom) {}
}
