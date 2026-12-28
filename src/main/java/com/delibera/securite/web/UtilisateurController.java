package com.delibera.securite.web;

import static com.delibera.securite.web.DocumentationSecurite.PROBLEME;
import static com.delibera.securite.web.DocumentationSecurite.TAG;
import static com.delibera.securite.web.DocumentationSecurite.TAG_DESCRIPTION;

import com.delibera.securite.service.CompteVue;
import com.delibera.securite.service.StatutCompte;
import com.delibera.securite.service.UtilisateurService;
import com.delibera.securite.web.UtilisateurDto.AffectationReponse;
import com.delibera.securite.web.UtilisateurDto.AffectationRequete;
import com.delibera.securite.web.UtilisateurDto.CreerUtilisateurRequete;
import com.delibera.securite.web.UtilisateurDto.FicheUtilisateurReponse;
import com.delibera.securite.web.UtilisateurDto.ModifierUtilisateurRequete;
import com.delibera.securite.web.UtilisateurDto.UtilisateurResumeReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Comptes de l'école (CU12). L'école est celle du jeton de l'administrateur. */
@RestController
@RequestMapping("/api/v1/utilisateurs")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class UtilisateurController {

  private final UtilisateurService utilisateurs;

  UtilisateurController(UtilisateurService utilisateurs) {
    this.utilisateurs = utilisateurs;
  }

  @Operation(
      summary = "Lister les comptes de l'école",
      description = "CU12. Permission : UTILISATEUR_GERER. Page triée par nom puis prénom ; "
          + "recherche facultative "
          + "dans le nom, le prénom et l'e-mail.")
  @ApiResponse(responseCode = "200", description = "Page de comptes")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<UtilisateurResumeReponse> lister(
      @Parameter(description = "Texte cherché dans le nom, le prénom et l'e-mail",
          example = "ndongo") @RequestParam(required = false) String recherche,
      @Parameter(description = "État du compte (décision 0036) ; absent : tous les états. Le "
          + "total de la page donne le nombre de comptes dans cet état.", example = "VERROUILLE")
          @RequestParam(required = false) StatutCompte statut,
      @ParameterObject @PageableDefault(size = 20, sort = {"nom", "prenom"}) Pageable page) {
    return utilisateurs.lister(recherche, statut, page).map(UtilisateurResumeReponse::de);
  }

  @Operation(
      summary = "Créer un compte et envoyer son lien d'activation, ou inviter un compte existant",
      description = "CU12. Permission : UTILISATEUR_GERER. Le compte est créé dans l'école de "
          + "l'administrateur, "
          + "avec ses premières affectations ; un lien d'activation valable 72 h part par e-mail. "
          + "Si l'e-mail est celui d'un compte d'une autre école, ce compte est invité "
          + "(décision 0044) : statut INVITATION_ENVOYEE et lien d'acceptation de 7 jours.")
  @ApiResponse(responseCode = "201", description = "Compte créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la ressource créée"),
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : rôle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "EMAIL_DEJA_UTILISE : adresse déjà utilisée, toutes écoles confondues",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "PERIMETRE_INTROUVABLE, PERIMETRE_INVALIDE, PERIODE_INVALIDE, "
          + "ROLE_INCOMPATIBLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping
  ResponseEntity<FicheUtilisateurReponse> creer(
      @Valid @RequestBody CreerUtilisateurRequete requete) {
    List<CompteVue.NouvelleAffectation> affectations = requete.affectations() == null
        ? List.of()
        : requete.affectations().stream().map(AffectationRequete::versService).toList();
    FicheUtilisateurReponse fiche = FicheUtilisateurReponse.de(utilisateurs.creer(
        requete.email(), requete.prenom(), requete.nom(), affectations));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(fiche.id()).toUri();
    return ResponseEntity.created(emplacement).body(fiche);
  }

  @Operation(
      summary = "Lire la fiche d'un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Identité, état, dernière connexion, "
          + "échecs, "
          + "verrouillage, sessions ouvertes, application d'authentification et affectations.")
  @ApiResponse(responseCode = "200", description = "Fiche du compte",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{utilisateurId}")
  FicheUtilisateurReponse fiche(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    return FicheUtilisateurReponse.de(utilisateurs.fiche(utilisateurId));
  }

  @Operation(
      summary = "Corriger l'identité d'un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Nom, prénom ou e-mail ; un champ "
          + "absent ne change pas.")
  @ApiResponse(responseCode = "200", description = "Compte modifié",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "EMAIL_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PatchMapping("/{utilisateurId}")
  FicheUtilisateurReponse modifier(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId,
      @Valid @RequestBody ModifierUtilisateurRequete requete) {
    return FicheUtilisateurReponse.de(utilisateurs.modifier(utilisateurId, requete.email(),
        requete.prenom(), requete.nom()));
  }

  @Operation(
      summary = "Désactiver un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Effet immédiat : les sessions "
          + "ouvertes sont fermées. "
          + "L'historique du compte est conservé. Sans effet sur un compte déjà désactivé.")
  @ApiResponse(responseCode = "200", description = "Fiche du compte après l'action",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/desactivation")
  FicheUtilisateurReponse desactiver(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    return FicheUtilisateurReponse.de(utilisateurs.desactiver(utilisateurId));
  }

  @Operation(
      summary = "Réactiver un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Sans effet sur un compte déjà actif.")
  @ApiResponse(responseCode = "200", description = "Fiche du compte après l'action",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/reactivation")
  FicheUtilisateurReponse reactiver(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    return FicheUtilisateurReponse.de(utilisateurs.reactiver(utilisateurId));
  }

  @Operation(
      summary = "Déverrouiller un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Lève le verrouillage avant la fin "
          + "des 15 minutes et "
          + "remet le compteur d'échecs à zéro.")
  @ApiResponse(responseCode = "200", description = "Fiche du compte après l'action",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "COMPTE_NON_VERROUILLE : le compte n'est pas verrouillé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/deverrouillage")
  FicheUtilisateurReponse deverrouiller(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    return FicheUtilisateurReponse.de(utilisateurs.deverrouiller(utilisateurId));
  }

  @Operation(
      summary = "Réinitialiser la double authentification d'un compte",
      description = "CU12 (application perdue, après vérification de l'identité de la "
          + "personne). Permission : "
          + "UTILISATEUR_GERER. Le secret TOTP est effacé et les sessions fermées ; à la "
          + "connexion "
          + "suivante, l'utilisateur enregistre une nouvelle application.")
  @ApiResponse(responseCode = "200", description = "Fiche du compte après l'action",
      content = @Content(schema = @Schema(implementation = FicheUtilisateurReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/reinitialisation-double-authentification")
  FicheUtilisateurReponse reinitialiserDoubleAuthentification(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    return FicheUtilisateurReponse.de(
        utilisateurs.reinitialiserDoubleAuthentification(utilisateurId));
  }

  @Operation(
      summary = "Renvoyer le lien d'activation",
      description = "CU12. Permission : UTILISATEUR_GERER. Un nouveau lien de 72 h part par "
          + "e-mail ; les liens "
          + "précédents ne sont plus valables.")
  @ApiResponse(responseCode = "204", description = "Lien envoyé")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "COMPTE_DEJA_ACTIVE : le compte est déjà activé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/lien-activation")
  ResponseEntity<Void> renvoyerLienActivation(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    utilisateurs.renvoyerLienActivation(utilisateurId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Retirer un compte de l'école",
      description = "Décision 0044. Permission : UTILISATEUR_GERER. Retire le rattachement du "
          + "compte à l'école, ses rôles dans l'école et ses sessions ouvertes sur elle, ou une "
          + "invitation en attente. Le compte et ses autres écoles ne changent pas.")
  @ApiResponse(responseCode = "204", description = "Compte retiré de l'école")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "DERNIER_RATTACHEMENT : seule école du compte, à désactiver plutôt",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/{utilisateurId}/rattachement")
  ResponseEntity<Void> retirerDeLEcole(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId) {
    utilisateurs.retirerDeLEcole(utilisateurId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Attribuer un rôle à un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Rôle prédéfini ou de l'école, sur "
          + "toute l'école, un "
          + "cycle ou un niveau de l'école, pour une période. Effet dès la requête suivante du "
              + "compte.")
  @ApiResponse(responseCode = "201", description = "Affectation créée",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la ressource créée"),
      content = @Content(schema = @Schema(implementation = AffectationReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte ou rôle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "PERIMETRE_INTROUVABLE, PERIMETRE_INVALIDE, PERIODE_INVALIDE, "
          + "ROLE_INCOMPATIBLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{utilisateurId}/affectations")
  ResponseEntity<AffectationReponse> affecterRole(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId,
      @Valid @RequestBody AffectationRequete requete) {
    AffectationReponse affectation = AffectationReponse.de(
        utilisateurs.affecterRole(utilisateurId, requete.versService()));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(affectation.id()).toUri();
    return ResponseEntity.created(emplacement).body(affectation);
  }

  @Operation(
      summary = "Retirer un rôle à un compte",
      description = "CU12. Permission : UTILISATEUR_GERER. Effet immédiat : les sessions "
          + "ouvertes du compte sont "
          + "fermées.")
  @ApiResponse(responseCode = "204", description = "Affectation retirée")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permission UTILISATEUR_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : compte ou affectation inconnu",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/{utilisateurId}/affectations/{affectationId}")
  ResponseEntity<Void> retirerAffectation(
      @Parameter(description = "Identifiant du compte", example = "12")
          @PathVariable Long utilisateurId,
      @Parameter(description = "Identifiant de l'affectation", example = "301")
          @PathVariable Long affectationId) {
    utilisateurs.retirerAffectation(utilisateurId, affectationId);
    return ResponseEntity.noContent().build();
  }
}
