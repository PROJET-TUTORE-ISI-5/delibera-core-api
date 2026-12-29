package com.delibera.portail.web;

import static com.delibera.portail.web.DocumentationPortail.PROBLEME;

import com.delibera.portail.service.AuthEtudiantService;
import com.delibera.portail.service.JetonsEtudiant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion des étudiants (décision 0048). Routes publiques ; le jeton de renouvellement voyage
 * dans le corps, comme sur l'application mobile du personnel : aucun cookie.
 */
@RestController
@RequestMapping("/api/v1/auth/etudiant")
@Tag(name = DocumentationPortail.TAG, description = DocumentationPortail.TAG_DESCRIPTION)
class AuthEtudiantController {

  private final AuthEtudiantService auth;

  AuthEtudiantController(AuthEtudiantService auth) {
    this.auth = auth;
  }

  record ActivationRequete(@NotBlank String ecole, @NotBlank String matricule,
      @NotBlank String code, @NotBlank String motDePasse) {}

  record ConnexionRequete(@NotBlank String ecole, @NotBlank String matricule,
      @NotBlank String motDePasse) {}

  record JetonRequete(@NotBlank String jetonRenouvellement) {}

  @Operation(summary = "Étudiant : employer le code d'activation et choisir son mot de passe",
      description = "Le code, remis par l'école, ne sert qu'une fois et vaut 30 jours ; il "
          + "remplace aussi un mot de passe oublié. Les autres sessions de l'étudiant se "
          + "ferment. Journal : COMPTE_ETUDIANT_ACTIVE.")
  @ApiResponse(responseCode = "200", description = "Session ouverte",
      content = @Content(schema = @Schema(implementation = JetonsEtudiant.class)))
  @ApiResponse(responseCode = "400", description = "Champ manquant",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "CODE_ACCES_INVALIDE : école, matricule ou "
          + "code faux, code expiré ou compte verrouillé (réponse neutre)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ECOLE_SUSPENDUE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOT_DE_PASSE_NON_CONFORME "
          + "(reglesNonRespectees) ; le code reste valable",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/activation")
  JetonsEtudiant activer(@Valid @RequestBody ActivationRequete r) {
    return auth.activer(r.ecole(), r.matricule(), r.code(), r.motDePasse());
  }

  @Operation(summary = "Étudiant : se connecter avec son matricule et son mot de passe",
      description = "Cinq échecs verrouillent le compte 15 minutes.")
  @ApiResponse(responseCode = "200", description = "Session ouverte",
      content = @Content(schema = @Schema(implementation = JetonsEtudiant.class)))
  @ApiResponse(responseCode = "400", description = "Champ manquant",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "IDENTIFIANTS_INVALIDES (réponse neutre)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ECOLE_SUSPENDUE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/connexion")
  JetonsEtudiant connecter(@Valid @RequestBody ConnexionRequete r) {
    return auth.connecter(r.ecole(), r.matricule(), r.motDePasse());
  }

  @Operation(summary = "Étudiant : nouveaux jetons avec le jeton de renouvellement",
      description = "Le jeton de renouvellement est remplacé à chaque appel.")
  @ApiResponse(responseCode = "200", description = "Nouveaux jetons",
      content = @Content(schema = @Schema(implementation = JetonsEtudiant.class)))
  @ApiResponse(responseCode = "401", description = "SESSION_EXPIREE ou SESSION_REVOQUEE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/renouvellement")
  JetonsEtudiant renouveler(@Valid @RequestBody JetonRequete r) {
    return auth.renouveler(r.jetonRenouvellement());
  }

  @Operation(summary = "Étudiant : se déconnecter")
  @ApiResponse(responseCode = "204", description = "Session fermée (ou déjà inconnue)")
  @PostMapping("/deconnexion")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void deconnecter(@RequestBody(required = false) JetonRequete r) {
    auth.deconnecter(r == null ? null : r.jetonRenouvellement());
  }
}
