package com.delibera.securite.web;

import com.delibera.commun.erreur.ExceptionMetier;
import com.delibera.commun.erreur.GestionnaireErreurs;
import com.delibera.securite.config.OriginesAutorisees;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.service.AuthService;
import com.delibera.securite.service.EchecAuthentificationException;
import com.delibera.securite.service.EmetteurJetonAcces;
import com.delibera.securite.service.EnrolementTotp;
import com.delibera.securite.service.JetonsSession;
import com.delibera.securite.service.ResultatConnexion;
import com.delibera.securite.web.AuthDto.ActivationRequete;
import com.delibera.securite.web.AuthDto.CodeRequete;
import com.delibera.securite.web.AuthDto.ConnexionReponse;
import com.delibera.securite.web.AuthDto.ConnexionRequete;
import com.delibera.securite.web.AuthDto.ContexteReinitialisationReponse;
import com.delibera.securite.web.AuthDto.ContexteReinitialisationRequete;
import com.delibera.securite.web.AuthDto.JetonEtapeRequete;
import com.delibera.securite.web.AuthDto.JetonsReponse;
import com.delibera.securite.web.AuthDto.MotDePasseInitialRequete;
import com.delibera.securite.web.AuthDto.MotDePasseOublieRequete;
import com.delibera.securite.web.AuthDto.ReinitialisationRequete;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connexion et sessions (CU00). Routes publiques ; le compte est retrouvé par le jeton d'étape ou
 * le cookie de renouvellement (décisions 0001 et 0004).
 */
@RestController
@RequestMapping(AuthController.CHEMIN)
@Tag(name = DocumentationSecurite.TAG, description = DocumentationSecurite.TAG_DESCRIPTION)
class AuthController {

  static final String CHEMIN = "/api/v1/auth";
  static final String COOKIE = "delibera_renouvellement";

  private final AuthService auth;
  private final SecuriteProprietes proprietes;

  AuthController(AuthService auth, SecuriteProprietes proprietes) {
    this.auth = auth;
    this.proprietes = proprietes;
  }

  @PostMapping("/connexion")
  @Operation(summary = "Vérifier l'e-mail et le mot de passe")
  ResponseEntity<ConnexionReponse> connecter(@Valid @RequestBody ConnexionRequete requete,
      HttpServletRequest http) {
    return repondre(auth.connecter(requete.email(), requete.motDePasse(), http.getRemoteAddr()));
  }

  @PostMapping("/activation")
  @Operation(summary = "Activer un compte avec son lien et choisir le mot de passe")
  ResponseEntity<ConnexionReponse> activer(@RequestBody ActivationRequete requete) {
    return repondre(auth.activer(requete.jeton(), requete.motDePasse()));
  }

  @PostMapping("/mot-de-passe-oublie")
  @Operation(summary = "Demander un lien de réinitialisation (réponse identique pour toute adresse)")
  ResponseEntity<Void> demanderReinitialisation(@RequestBody MotDePasseOublieRequete requete) {
    auth.demanderReinitialisation(requete.email());
    return ResponseEntity.accepted().build();
  }

  @PostMapping("/reinitialisation")
  @Operation(summary = "Choisir un nouveau mot de passe avec le lien de réinitialisation")
  ResponseEntity<Void> reinitialiser(@RequestBody ReinitialisationRequete requete) {
    auth.reinitialiser(requete.jeton(), requete.nouveauMotDePasse());
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/reinitialisation/contexte")
  @Operation(summary = "Lire l'adresse d'un lien de réinitialisation encore valable",
      description = "CU18, décision 0037. Écran « Nouveau mot de passe » : adresse du compte, ou "
          + "LIEN_INVALIDE (401) si le lien a expiré, a servi ou a été remplacé. Lecture seule.")
  ContexteReinitialisationReponse contexteReinitialisation(
      @RequestBody ContexteReinitialisationRequete requete) {
    return new ContexteReinitialisationReponse(
        auth.adresseDuLienDeReinitialisation(requete.jeton()));
  }

  @PostMapping("/code")
  @Operation(summary = "Étapes CODE_TOTP et CODE_EMAIL : vérifier le code de l'application ou "
      + "celui reçu par e-mail")
  ResponseEntity<ConnexionReponse> verifierCode(@RequestBody CodeRequete requete) {
    return repondre(auth.verifierCode(requete.jetonEtape(), requete.code()));
  }

  @PostMapping("/code/renvoi")
  @Operation(summary = "Étape CODE_EMAIL : envoyer un nouveau code",
      description = "Décision 0038. Renvoie un nouveau jeton d'étape ; l'ancien code ne vaut "
          + "plus rien. RENVOI_TROP_TOT (429, secondesRestantes) moins de 45 s après l'envoi "
          + "précédent.")
  ConnexionReponse renvoyerCode(@RequestBody JetonEtapeRequete requete) {
    return ConnexionReponse.de(auth.renvoyerCode(requete.jetonEtape()));
  }

  @PostMapping("/mot-de-passe-initial")
  @Operation(summary = "Étape CHANGEMENT_MOT_DE_PASSE : choisir un nouveau mot de passe")
  ResponseEntity<ConnexionReponse> changerMotDePasseInitial(
      @RequestBody MotDePasseInitialRequete requete) {
    return repondre(auth.changerMotDePasseInitial(requete.jetonEtape(),
        requete.nouveauMotDePasse()));
  }

  @PostMapping("/enrolement")
  @Operation(summary = "Étape ENROLEMENT_TOTP : obtenir le secret et l'URI du QR code")
  EnrolementTotp demarrerEnrolement(@RequestBody JetonEtapeRequete requete) {
    return auth.demarrerEnrolement(requete.jetonEtape());
  }

  @PostMapping("/enrolement/confirmation")
  @Operation(summary = "Étape ENROLEMENT_TOTP : confirmer avec un code de la nouvelle application")
  ResponseEntity<ConnexionReponse> confirmerEnrolement(@RequestBody CodeRequete requete) {
    return repondre(auth.confirmerEnrolement(requete.jetonEtape(), requete.code()));
  }

  @PostMapping("/renouvellement")
  @Operation(summary = "Obtenir un nouveau jeton d'accès avec le cookie de renouvellement")
  ResponseEntity<?> renouveler(@CookieValue(name = COOKIE, required = false) String jeton,
      @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origine) {
    try {
      verifierOrigine(origine);
      JetonsSession jetons = auth.renouveler(jeton);
      return ResponseEntity.ok()
          .header(HttpHeaders.SET_COOKIE, cookie(jetons.jetonRenouvellement(),
              jetons.dureeCookie()).toString())
          .body(new JetonsReponse(jetons.jetonAcces(), jetons.expireDans()));
    } catch (OptimisticLockingFailureException memeJetonEnMemeTemps) {
      return refuser(EchecAuthentificationException.renouvellementConcurrent());
    } catch (EchecAuthentificationException refus) {
      return refuser(refus);
    }
  }

  @PostMapping("/deconnexion")
  @Operation(summary = "Fermer la session (cookie de renouvellement ou jeton d'accès)")
  ResponseEntity<Void> deconnecter(@CookieValue(name = COOKIE, required = false) String jeton,
      @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origine,
      Authentication authentification) {
    if (jeton != null) {
      verifierOrigine(origine);
      auth.deconnecterParJeton(jeton);
    } else if (authentification instanceof JwtAuthenticationToken acces
        && acces.getToken().getClaims().get(EmetteurJetonAcces.CLAIM_SESSION)
            instanceof Number session) {
      auth.deconnecter(session.longValue());
    }
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
        .build();
  }

  /** Pose le cookie quand la session s'ouvre ; renvoie l'étape suivante sinon. */
  private ResponseEntity<ConnexionReponse> repondre(ResultatConnexion resultat) {
    ResponseEntity.BodyBuilder reponse = ResponseEntity.ok();
    if (resultat.estOuverte()) {
      reponse.header(HttpHeaders.SET_COOKIE, cookie(resultat.session().jetonRenouvellement(),
          resultat.session().dureeCookie()).toString());
    }
    return reponse.body(ConnexionReponse.de(resultat));
  }

  /**
   * Refus de renouvellement : le cookie est effacé, sauf pour un renouvellement concurrent, où
   * l'autre onglet vient de poser le bon cookie.
   */
  private ResponseEntity<ProblemDetail> refuser(ExceptionMetier refus) {
    ProblemDetail probleme = GestionnaireErreurs.probleme(refus.getStatut(), refus.getTitre(),
        refus.getCode(), refus.getMessage());
    refus.getProprietes().forEach(probleme::setProperty);
    ResponseEntity.BodyBuilder reponse = ResponseEntity.status(refus.getStatut());
    if (!"RENOUVELLEMENT_CONCURRENT".equals(refus.getCode())) {
      reponse.header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
    }
    return reponse.body(probleme);
  }

  /** Seules ces deux routes lisent le cookie : elles exigent une origine autorisée. */
  private void verifierOrigine(String origine) {
    if (!OriginesAutorisees.autorisee(proprietes.originesAutorisees(), origine)) {
      throw EchecAuthentificationException.origineNonAutorisee();
    }
  }

  private static ResponseCookie cookie(String valeur, Duration duree) {
    return ResponseCookie.from(COOKIE, valeur)
        .httpOnly(true)
        .secure(true)
        .sameSite("Strict")
        .path(CHEMIN)
        .maxAge(duree.isNegative() ? Duration.ZERO : duree)
        .build();
  }
}
