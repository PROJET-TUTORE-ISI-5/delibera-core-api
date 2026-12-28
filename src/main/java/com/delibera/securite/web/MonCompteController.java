package com.delibera.securite.web;

import static com.delibera.securite.web.DocumentationSecurite.PROBLEME;
import static com.delibera.securite.web.DocumentationSecurite.TAG;
import static com.delibera.securite.web.DocumentationSecurite.TAG_DESCRIPTION;

import com.delibera.securite.service.ChangementEcoleService;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.delibera.securite.service.MonCompteService;
import com.delibera.securite.web.MonCompteDto.ApplicationReponse;
import com.delibera.securite.web.MonCompteDto.ChangerMotDePasseRequete;
import com.delibera.securite.web.MonCompteDto.CodeTotpRequete;
import com.delibera.securite.web.MonCompteDto.EcoleActiveRequete;
import com.delibera.securite.web.MonCompteDto.FermetureReponse;
import com.delibera.securite.web.MonCompteDto.MonCompteReponse;
import com.delibera.securite.web.MonCompteDto.SessionReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * « Mon compte » : routes authentifiées, sans permission particulière. Hors de
 * {@code /api/v1/auth/**}, elles passent par {@code VerificationSessionFilter} comme toute
 * l'API ; le compte est celui du jeton ({@code sub}), jamais un identifiant envoyé par le client.
 */
@RestController
@RequestMapping("/api/v1/moi")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class MonCompteController {

  private final MonCompteService monCompte;
  private final ChangementEcoleService changementEcole;

  MonCompteController(MonCompteService monCompte, ChangementEcoleService changementEcole) {
    this.monCompte = monCompte;
    this.changementEcole = changementEcole;
  }

  @Operation(
      summary = "Lire son compte : profil, rôles, permissions, double authentification",
      description = "Menu du client, « Vos accès » de la première connexion et « Mon compte ». "
          + "Permission : authentifié (tout compte connecté). Seuls les rôles valables "
          + "aujourd'hui, dans le fuseau de l'école, sont renvoyés.")
  @ApiResponse(responseCode = "200", description = "Compte de l'utilisateur connecté",
      content = @Content(schema = @Schema(implementation = MonCompteReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE si sa session n'est plus ouverte",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  MonCompteReponse lire(@AuthenticationPrincipal Jwt jeton) {
    return MonCompteReponse.de(monCompte.lire(utilisateur(jeton)));
  }

  @Operation(
      summary = "Changer son mot de passe",
      description = "« Mon compte ». Permission : authentifié. Le mot de passe actuel est "
          + "vérifié (un échec compte dans les 5 échecs du verrouillage), puis la politique de "
          + "mot de passe s'applique au nouveau. Les autres sessions du compte sont fermées ; "
          + "celle de la requête reste ouverte.")
  @ApiResponse(responseCode = "204", description = "Mot de passe changé")
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOT_DE_PASSE_ACTUEL_INCORRECT ; "
      + "MOT_DE_PASSE_NON_CONFORME, avec reglesNonRespectees",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "423", description = "COMPTE_VERROUILLE, avec verrouilleJusqua "
      + "(UTC) : trop d'échecs",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/mot-de-passe")
  ResponseEntity<Void> changerMotDePasse(@AuthenticationPrincipal Jwt jeton,
      @Valid @RequestBody ChangerMotDePasseRequete requete) {
    monCompte.changerMotDePasse(utilisateur(jeton), session(jeton), requete.motDePasseActuel(),
        requete.nouveauMotDePasse());
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Lister ses sessions ouvertes",
      description = "« Mon compte ». Permission : authentifié. Sessions ni fermées ni expirées, "
          + "de la plus récemment active à la plus ancienne ; celle de la requête est marquée "
          + "« courante ».")
  @ApiResponse(responseCode = "200", description = "Sessions ouvertes",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = SessionReponse.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/sessions")
  List<SessionReponse> listerSessions(@AuthenticationPrincipal Jwt jeton) {
    return monCompte.listerSessions(utilisateur(jeton), session(jeton)).stream()
        .map(SessionReponse::de)
        .toList();
  }

  @Operation(
      summary = "Fermer une de ses sessions",
      description = "« Mon compte ». Permission : authentifié, sur ses propres sessions "
          + "seulement. La session de la requête peut être fermée (comme une déconnexion).")
  @ApiResponse(responseCode = "204", description = "Session fermée")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : session inconnue, "
      + "déjà fermée, ou d'un autre compte",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/sessions/{sessionId}")
  ResponseEntity<Void> fermerSession(@AuthenticationPrincipal Jwt jeton,
      @Parameter(description = "Identifiant de la session", example = "48")
          @PathVariable Long sessionId) {
    monCompte.fermerSession(utilisateur(jeton), sessionId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Fermer toutes ses autres sessions",
      description = "« Mon compte ». Permission : authentifié. Toutes les sessions du compte "
          + "sont fermées, sauf celle de la requête.")
  @ApiResponse(responseCode = "200", description = "Sessions fermées",
      content = @Content(schema = @Schema(implementation = FermetureReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/sessions/fermeture-des-autres")
  FermetureReponse fermerAutresSessions(@AuthenticationPrincipal Jwt jeton) {
    return new FermetureReponse(
        monCompte.fermerAutresSessions(utilisateur(jeton), session(jeton)));
  }

  @Operation(
      summary = "Activer une application d'authentification",
      description = "« Mon compte », décision 0038. Permission : authentifié. Pour un compte "
          + "qui n'en a pas : renvoie la clé et l'URI de la nouvelle application, à confirmer "
          + "par /moi/application-authentification/confirmation. Ensuite, son code remplace le "
          + "code par e-mail à la connexion.")
  @ApiResponse(responseCode = "200", description = "Application à enregistrer",
      content = @Content(schema = @Schema(implementation = ApplicationReponse.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "APPLICATION_DEJA_ENREGISTREE : utiliser le "
      + "changement d'application",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "423", description = "COMPTE_VERROUILLE, avec verrouilleJusqua",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/application-authentification/activation")
  ApplicationReponse demarrerActivationApplication(@AuthenticationPrincipal Jwt jeton) {
    return ApplicationReponse.de(monCompte.demarrerActivationApplication(utilisateur(jeton)));
  }

  @Operation(
      summary = "Commencer le changement d'application d'authentification",
      description = "« Mon compte » (nouveau téléphone). Permission : authentifié. Un code de "
          + "l'application actuelle est exigé (un code faux compte dans les 5 échecs du "
          + "verrouillage). Renvoie la clé et l'URI de la nouvelle application ; l'ancienne "
          + "reste seule valable jusqu'à la confirmation.")
  @ApiResponse(responseCode = "200", description = "Nouvelle application à enregistrer",
      content = @Content(schema = @Schema(implementation = ApplicationReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "AUCUNE_APPLICATION_AUTHENTIFICATION : le "
      + "compte n'a pas d'application à remplacer",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CODE_INVALIDE, avec tentativesRestantes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "423", description = "COMPTE_VERROUILLE, avec verrouilleJusqua",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/application-authentification")
  ApplicationReponse demarrerChangementApplication(@AuthenticationPrincipal Jwt jeton,
      @Valid @RequestBody CodeTotpRequete requete) {
    return ApplicationReponse.de(
        monCompte.demarrerChangementApplication(utilisateur(jeton), requete.code()));
  }

  @Operation(
      summary = "Confirmer la nouvelle application d'authentification",
      description = "« Mon compte ». Permission : authentifié. Un code de la nouvelle "
          + "application la confirme ; elle remplace alors l'ancienne.")
  @ApiResponse(responseCode = "204", description = "Nouvelle application enregistrée")
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré ; "
      + "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "ENROLEMENT_NON_DEMARRE : aucune nouvelle "
      + "application demandée",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CODE_INVALIDE, avec tentativesRestantes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "423", description = "COMPTE_VERROUILLE, avec verrouilleJusqua",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/application-authentification/confirmation")
  ResponseEntity<Void> confirmerChangementApplication(@AuthenticationPrincipal Jwt jeton,
      @Valid @RequestBody CodeTotpRequete requete) {
    monCompte.confirmerChangementApplication(utilisateur(jeton), requete.code());
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Changer d'école",
      description = "Décision 0044. Permission : authentifié. Fait travailler la session dans "
          + "une autre école du compte (rattachement accepté et actif, école active) et renvoie "
          + "un jeton d'accès pour elle, sans nouvelle double authentification. Le cookie de "
          + "renouvellement ne change pas ; l'école devient celle de la prochaine connexion.")
  @ApiResponse(responseCode = "200", description = "Jeton d'accès pour l'école choisie")
  @ApiResponse(responseCode = "401", description = "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Accès refusé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ECOLE_INACCESSIBLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecole-active")
  AuthDto.JetonsReponse changerEcole(@AuthenticationPrincipal Jwt jeton,
      @Valid @RequestBody EcoleActiveRequete requete) {
    EmetteurJetonAcces.JetonAcces acces =
        changementEcole.changer(utilisateur(jeton), session(jeton), requete.ecoleId());
    return new AuthDto.JetonsReponse(acces.valeur(), acces.expireDans());
  }

  private static Long session(Jwt jeton) {
    if (jeton.getClaims().get(EmetteurJetonAcces.CLAIM_SESSION) instanceof Number session) {
      return session.longValue();
    }
    throw EchecAuthentificationException.sessionRevoquee();
  }

  private static Long utilisateur(Jwt jeton) {
    try {
      return Long.valueOf(jeton.getSubject());
    } catch (NumberFormatException | NullPointerException sansCompte) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
  }
}
