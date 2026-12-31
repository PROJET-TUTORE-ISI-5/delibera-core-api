package com.delibera.notification.web;

import com.delibera.notification.config.PushProprietes;
import com.delibera.notification.domaine.AppareilPush;
import com.delibera.notification.domaine.CanalPush;
import com.delibera.notification.service.AppareilsPushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Appareils inscrits aux notifications push de l'utilisateur connecté (décision 0051). */
@RestController
@RequestMapping("/api/v1/notifications/appareils")
@Tag(name = "M10 – Notifications", description = "Notifications de la cloche de l'utilisateur "
    + "connecté : jury, réclamations, résultats publiés. Conservées 15 jours.")
class AppareilPushController {

  private static final String PROBLEME = "application/problem+json";

  private final AppareilsPushService service;
  private final PushProprietes proprietes;

  AppareilPushController(AppareilsPushService service, PushProprietes proprietes) {
    this.service = service;
    this.proprietes = proprietes;
  }

  @Schema(description = "Réglage du push web de la plateforme")
  record PushWeb(
      @Schema(description = "Clé publique VAPID (base64url), à passer au navigateur pour "
          + "l'abonnement ; null si le push web n'est pas configuré", nullable = true)
          String clePublique) {}

  @Operation(summary = "Lire la clé publique du push web",
      description = "Clé VAPID de la plateforme : le navigateur en a besoin pour s'abonner. "
          + "Null quand l'exploitant n'a pas configuré le push web : le site n'offre alors pas "
          + "l'interrupteur.")
  @ApiResponse(responseCode = "200", description = "Réglage du push web")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Jeton d'un étudiant (portail)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/web")
  PushWeb pushWeb() {
    return new PushWeb(proprietes.webPushConfigure() ? proprietes.vapidClePublique() : null);
  }

  @Schema(description = "Appareil à inscrire : jeton Expo, ou abonnement Web Push et ses clés")
  record InscriptionAppareil(
      @Schema(example = "EXPO") @NotNull CanalPush canal,
      @Schema(description = "Jeton Expo, ou adresse d'abonnement Web Push",
          example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]")
          @NotBlank @Size(max = AppareilPush.JETON_MAX) String jeton,
      @Schema(description = "Clé publique de l'abonnement Web Push ; absente pour Expo",
          nullable = true) @Size(max = 200) String cleP256dh,
      @Schema(description = "Secret d'authentification de l'abonnement Web Push ; absent pour "
          + "Expo", nullable = true) @Size(max = 100) String cleAuth,
      @Schema(description = "Nom de l'appareil, pour la personne", nullable = true,
          example = "Pixel 8") @Size(max = AppareilPush.LIBELLE_MAX) String libelle) {}

  @Schema(description = "Appareil à retirer")
  record RetraitAppareil(
      @Schema(example = "ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]")
          @NotBlank @Size(max = AppareilPush.JETON_MAX) String jeton) {}

  @Operation(summary = "Inscrire mon appareil aux notifications push",
      description = "L'interrupteur « Notifications push » de « Mon compte », sur cet appareil. "
          + "Chaque nouvelle notification de la cloche y est poussée, avec son titre et son "
          + "texte. Un jeton déjà inscrit par un autre compte passe au compte connecté. Rien "
          + "n'est journalisé.")
  @ApiResponse(responseCode = "204", description = "Appareil inscrit")
  @ApiResponse(responseCode = "400", description = "Corps invalide",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Jeton d'un étudiant (portail)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "JETON_PUSH_INVALIDE : jeton Expo ou "
          + "abonnement Web Push mal formé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void inscrire(@Valid @RequestBody InscriptionAppareil corps) {
    service.inscrire(corps.canal(), corps.jeton(), corps.cleP256dh(), corps.cleAuth(),
        corps.libelle());
  }

  @Operation(summary = "Retirer mon appareil des notifications push",
      description = "Interrupteur coupé, ou déconnexion de l'appareil. Sans effet si "
          + "l'appareil n'est pas inscrit pour le compte connecté.")
  @ApiResponse(responseCode = "204", description = "Appareil retiré")
  @ApiResponse(responseCode = "400", description = "Corps invalide",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "Jeton d'un étudiant (portail)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/retrait")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void retirer(@Valid @RequestBody RetraitAppareil corps) {
    service.retirer(corps.jeton());
  }
}
