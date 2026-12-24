package com.delibera.securite.web;

import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.service.AuthService;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.web.AuthDto.CodeRequete;
import com.delibera.securite.web.AuthDto.ConnexionRequete;
import com.delibera.securite.web.AuthDto.JetonEtapeRequete;
import com.delibera.securite.web.AuthDto.MotDePasseInitialRequete;
import com.delibera.securite.web.AuthMobileDto.ConnexionMobileReponse;
import com.delibera.securite.web.AuthMobileDto.JetonRenouvellementRequete;
import com.delibera.securite.web.AuthMobileDto.JetonsMobileReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion et sessions de l'application mobile (CU00, décision 0008). Mêmes étapes et mêmes
 * règles que {@link AuthController}, mais le jeton de renouvellement voyage dans le corps : aucun
 * cookie posé ni lu, donc aucune vérification de l'en-tête {@code Origin}. Les sessions ouvertes
 * ici portent le canal {@link CanalSession#MOBILE}.
 */
@RestController
@RequestMapping(AuthMobileController.CHEMIN)
@Tag(name = DocumentationSecurite.TAG, description = DocumentationSecurite.TAG_DESCRIPTION)
class AuthMobileController {

  static final String CHEMIN = "/api/v1/auth/mobile";

  private final AuthService auth;

  AuthMobileController(AuthService auth) {
    this.auth = auth;
  }

  @PostMapping("/connexion")
  @Operation(summary = "Mobile : vérifier l'e-mail et le mot de passe")
  ConnexionMobileReponse connecter(@Valid @RequestBody ConnexionRequete requete,
      HttpServletRequest http) {
    return ConnexionMobileReponse.de(auth.connecter(requete.email(), requete.motDePasse(),
        http.getRemoteAddr(), CanalSession.MOBILE));
  }

  @PostMapping("/code")
  @Operation(summary = "Mobile, étapes CODE_TOTP et CODE_EMAIL : vérifier le code de "
      + "l'application ou celui reçu par e-mail")
  ConnexionMobileReponse verifierCode(@RequestBody CodeRequete requete) {
    return ConnexionMobileReponse.de(
        auth.verifierCode(requete.jetonEtape(), requete.code(), CanalSession.MOBILE));
  }

  @PostMapping("/code/renvoi")
  @Operation(summary = "Mobile, étape CODE_EMAIL : envoyer un nouveau code (décision 0038)")
  ConnexionMobileReponse renvoyerCode(@RequestBody JetonEtapeRequete requete) {
    return ConnexionMobileReponse.de(auth.renvoyerCode(requete.jetonEtape()));
  }

  @PostMapping("/mot-de-passe-initial")
  @Operation(summary = "Mobile, étape CHANGEMENT_MOT_DE_PASSE : choisir un nouveau mot de passe")
  ConnexionMobileReponse changerMotDePasseInitial(@RequestBody MotDePasseInitialRequete requete) {
    return ConnexionMobileReponse.de(auth.changerMotDePasseInitial(requete.jetonEtape(),
        requete.nouveauMotDePasse(), CanalSession.MOBILE));
  }

  @PostMapping("/enrolement/confirmation")
  @Operation(summary = "Mobile, étape ENROLEMENT_TOTP : confirmer avec un code de l'application")
  ConnexionMobileReponse confirmerEnrolement(@RequestBody CodeRequete requete) {
    return ConnexionMobileReponse.de(
        auth.confirmerEnrolement(requete.jetonEtape(), requete.code(), CanalSession.MOBILE));
  }

  @PostMapping("/renouvellement")
  @Operation(summary = "Mobile : nouveaux jetons avec le jeton de renouvellement du corps")
  JetonsMobileReponse renouveler(@RequestBody(required = false)
      JetonRenouvellementRequete requete) {
    try {
      return JetonsMobileReponse.de(auth.renouveler(jeton(requete)));
    } catch (OptimisticLockingFailureException memeJetonEnMemeTemps) {
      throw EchecAuthentificationException.renouvellementConcurrent();
    }
  }

  @PostMapping("/deconnexion")
  @Operation(summary = "Mobile : fermer la session du jeton de renouvellement du corps")
  ResponseEntity<Void> deconnecter(@RequestBody(required = false)
      JetonRenouvellementRequete requete) {
    String jeton = jeton(requete);
    if (jeton != null) {
      auth.deconnecterParJeton(jeton);
    }
    return ResponseEntity.noContent().build();
  }

  /** Corps absent ou sans jeton : traité comme un cookie absent (401 SESSION_EXPIREE). */
  private static String jeton(JetonRenouvellementRequete requete) {
    return requete == null || requete.jetonRenouvellement() == null
        || requete.jetonRenouvellement().isBlank() ? null : requete.jetonRenouvellement();
  }
}
