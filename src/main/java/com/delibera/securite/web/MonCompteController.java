package com.delibera.securite.web;

import static com.delibera.securite.web.DocumentationSecurite.PROBLEME;
import static com.delibera.securite.web.DocumentationSecurite.TAG;
import static com.delibera.securite.web.DocumentationSecurite.TAG_DESCRIPTION;

import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.MonCompteService;
import com.delibera.securite.web.MonCompteDto.MonCompteReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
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

  MonCompteController(MonCompteService monCompte) {
    this.monCompte = monCompte;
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

  private static Long utilisateur(Jwt jeton) {
    try {
      return Long.valueOf(jeton.getSubject());
    } catch (NumberFormatException | NullPointerException sansCompte) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
  }
}
