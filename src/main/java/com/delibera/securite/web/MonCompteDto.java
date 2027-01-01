package com.delibera.securite.web;

import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.service.CompteCourant;
import com.delibera.securite.service.DesignationJury;
import com.delibera.securite.service.EnrolementTotp;
import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.service.SessionOuverte;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
      @Schema(description = "Jurys où l'utilisateur est désigné, clôturés compris")
          List<DesignationJury> jurys,
      @Schema(description = "Dernier changement du mot de passe", example = "2026-09-02T10:15:00Z",
          nullable = true) Instant motDePasseModifieLe,
      @Schema(description = "État de la double authentification")
          DoubleAuthentificationReponse doubleAuthentification,
      @Schema(description = "Autres écoles du compte, par nom, vers lesquelles changer "
          + "(décision 0044) ; vide pour un compte à une seule école")
          List<EcoleReponse> autresEcoles) {

    static MonCompteReponse de(CompteCourant compte) {
      return new MonCompteReponse(compte.id(), compte.prenom(), compte.nom(), compte.email(),
          compte.creeLe(),
          compte.ecole() == null ? null : EcoleReponse.de(compte.ecole()),
          compte.administrateurPlateforme(),
          compte.roles().stream().map(AffectationReponse::de).toList(),
          compte.permissions(), compte.jurys(), compte.motDePasseModifieLe(),
          new DoubleAuthentificationReponse(compte.doubleAuthentification().exigee(),
              compte.doubleAuthentification().enregistreeLe()),
          compte.autresEcoles().stream()
              .map(EcoleReponse::de).toList());
    }
  }

  @Schema(description = "École du compte")
  record EcoleReponse(
      @Schema(description = "Identifiant", example = "3") Long id,
      @Schema(description = "Nom", example = "École d'exemple") String nom,
      @Schema(description = "Sigle", example = "EDE") String sigle,
      @Schema(description = "Code de l'école, qui donne son adresse (décision 0053)",
          example = "EDE") String code,
      @Schema(description = "Adresse de son espace web ; nulle tant qu'aucune adresse par école "
          + "n'est configurée, ou pour un ancien code à corriger", nullable = true,
          example = "https://ede.delibera.space") String adresse) {

    static EcoleReponse de(CompteCourant.Ecole e) {
      return new EcoleReponse(e.id(), e.nom(), e.sigle(), e.code(), e.adresse());
    }
  }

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

  @Schema(description = "Changement du mot de passe depuis « Mon compte ». La politique de mot "
      + "de passe s'applique au nouveau ; les autres sessions du compte sont fermées.")
  record ChangerMotDePasseRequete(
      @Schema(description = "Mot de passe actuel", example = "Ancien2026Mdp")
          @NotNull(message = "Le mot de passe actuel est obligatoire.") String motDePasseActuel,
      @Schema(description = "Nouveau mot de passe", example = "Nouveau2026Mdp")
          @NotNull(message = "Le nouveau mot de passe est obligatoire.")
          String nouveauMotDePasse) {}

  @Schema(description = "École où faire travailler la session (décision 0044)")
  record EcoleActiveRequete(
      @Schema(description = "Identifiant de l'école", example = "3")
          @NotNull(message = "Choisissez l'école.") Long ecoleId) {}

  @Schema(description = "Code à 6 chiffres d'une application d'authentification")
  record CodeTotpRequete(
      @Schema(description = "Code affiché par l'application", example = "123456")
          @NotBlank(message = "Le code est obligatoire.")
          @Pattern(regexp = "[0-9]{6}", message = "Le code compte 6 chiffres.") String code) {}

  @Schema(description = "Nouvelle application d'authentification à enregistrer : le client "
      + "dessine le QR code à partir de l'URI")
  record ApplicationReponse(
      @Schema(description = "Clé secrète en base32, pour la saisie manuelle",
          example = "JBSWY3DPEHPK3PXP") String secret,
      @Schema(description = "URI otpauth:// du QR code",
          example = "otpauth://totp/D%C3%A9lib%C3%A9ra%20(EDE):a.ndongo%40ecole.test"
              + "?secret=JBSWY3DPEHPK3PXP&issuer=D%C3%A9lib%C3%A9ra%20(EDE)") String uri) {

    static ApplicationReponse de(EnrolementTotp enrolement) {
      return new ApplicationReponse(enrolement.secret(), enrolement.uri());
    }
  }

  @Schema(description = "Session ouverte du compte. Instants en UTC.")
  record SessionReponse(
      @Schema(description = "Identifiant de la session", example = "48") Long id,
      @Schema(description = "Navigateur et système (en-tête User-Agent)", nullable = true,
          example = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Firefox/133.0") String appareil,
      @Schema(description = "Adresse IP de la connexion", nullable = true,
          example = "192.0.2.10") String adresseIp,
      @Schema(description = "Ouverture", example = "2026-12-07T08:00:00Z") Instant ouverteLe,
      @Schema(description = "Dernière activité", example = "2026-12-07T08:25:00Z")
          Instant derniereActivite,
      @Schema(description = "Client : site web ou application mobile (décision 0008)",
          example = "WEB") CanalSession canal,
      @Schema(description = "Vrai pour la session de cette requête", example = "true")
          boolean courante) {

    static SessionReponse de(SessionOuverte session) {
      return new SessionReponse(session.id(), session.appareil(), session.adresseIp(),
          session.ouverteLe(), session.derniereActivite(), session.canal(),
          session.courante());
    }
  }

  @Schema(description = "Résultat de la fermeture des autres sessions")
  record FermetureReponse(
      @Schema(description = "Nombre de sessions fermées", example = "2") int sessionsFermees) {}
}
