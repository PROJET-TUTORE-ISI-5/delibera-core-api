package com.delibera.ecole.web;

import static com.delibera.ecole.web.DocumentationEcole.PROBLEME;
import static com.delibera.ecole.web.DocumentationEcole.TAG;
import static com.delibera.ecole.web.DocumentationEcole.TAG_DESCRIPTION;

import com.delibera.ecole.service.GestionEcolesService;
import com.delibera.ecole.service.VuesEcole;
import com.delibera.ecole.web.EcoleDto.AdministrateurRequete;
import com.delibera.ecole.web.EcoleDto.CorrigerCodeRequete;
import com.delibera.ecole.web.EcoleDto.CreerEcoleRequete;
import com.delibera.ecole.web.EcoleDto.EcoleReponse;
import com.delibera.ecole.web.EcoleDto.ModifierEcoleRequete;
import com.delibera.ecole.web.EcoleDto.SuspensionRequete;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Console de la plateforme (CU15) : écoles clientes et utilisation. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class EcoleController {

  private static final String REFUS_401 = "Jeton absent, invalide ou expiré";
  private static final String REFUS_403 =
      "ACCES_REFUSE : réservé à l'administrateur de la plateforme (ECOLE_GERER)";

  private final GestionEcolesService ecoles;

  EcoleController(GestionEcolesService ecoles) {
    this.ecoles = ecoles;
  }

  @Operation(summary = "Lister les écoles clientes",
      description = "CU15. Permission : ECOLE_GERER. Tri par défaut : code.")
  @ApiResponse(responseCode = "200", description = "Page d'écoles")
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ecoles")
  Page<EcoleReponse> lister(@ParameterObject Pageable page) {
    return ecoles.lister(page).map(EcoleReponse::de);
  }

  @Operation(summary = "Créer une école et son premier administrateur",
      description = "CU15. Permission : ECOLE_GERER. L'école est créée active ; son "
          + "administrateur reçoit le rôle « Administrateur d'école » et un lien d'activation "
          + "valable 72 h. Si l'adresse est celle d'un compte d'une autre école, ce compte est "
          + "invité (décision 0045). Si c'est celle de la plateforme, rien n'est créé.")
  @ApiResponse(responseCode = "201", description = "École créée",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de l'école"),
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides (sigle manquant…)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409",
      description = "CODE_ECOLE_DEJA_UTILISE, EMAIL_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CODE_ECOLE_RESERVE, FUSEAU_HORAIRE_INVALIDE, "
      + "SIGLE_INVALIDE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecoles")
  ResponseEntity<EcoleReponse> creer(@Valid @RequestBody CreerEcoleRequete requete) {
    EcoleReponse ecole = EcoleReponse.de(ecoles.creer(
        new VuesEcole.NouvelleEcole(requete.code(), requete.nom(), requete.sigle(),
            requete.fuseauHoraire(), requete.doubleAuthentification()),
        nouvel(requete.administrateur())));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(ecole.id()).toUri();
    return ResponseEntity.created(emplacement).body(ecole);
  }

  @Operation(summary = "Lire une école", description = "CU15. Permission : ECOLE_GERER.")
  @ApiResponse(responseCode = "200", description = "École",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ecoles/{ecoleId}")
  EcoleReponse lire(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId) {
    return EcoleReponse.de(ecoles.lire(ecoleId));
  }

  @Operation(summary = "Modifier une école",
      description = "CU15. Permission : ECOLE_GERER. Nom, fuseau horaire ou double "
          + "authentification ; un champ absent ne change pas. Activer la double "
          + "authentification ne ferme pas les sessions : le code est demandé à la connexion "
          + "suivante.")
  @ApiResponse(responseCode = "200", description = "École modifiée",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "FUSEAU_HORAIRE_INVALIDE, NOM_OBLIGATOIRE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PatchMapping("/ecoles/{ecoleId}")
  EcoleReponse modifier(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Valid @RequestBody ModifierEcoleRequete requete) {
    return EcoleReponse.de(ecoles.modifier(ecoleId, requete.nom(), requete.fuseauHoraire(),
        requete.doubleAuthentification()));
  }

  @Operation(summary = "Corriger l'ancien code d'une école",
      description = "Décision 0053. Permission : ECOLE_GERER. Seulement pour un code qui ne peut "
          + "pas servir d'adresse (« _ », « - » au bord ou code réservé, voir codeACorriger), et "
          + "une seule fois : le nouveau code ne se modifie plus. Les étudiants se connectent "
          + "ensuite avec le nouveau code. Journalisé (ECOLE_MODIFIEE).")
  @ApiResponse(responseCode = "200", description = "École, avec son nouveau code",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Code absent ou mal formé",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "CODE_ECOLE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "CODE_ECOLE_NON_MODIFIABLE, "
      + "CODE_ECOLE_INVALIDE, CODE_ECOLE_RESERVE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/ecoles/{ecoleId}/code")
  EcoleReponse corrigerCode(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Valid @RequestBody CorrigerCodeRequete requete) {
    return EcoleReponse.de(ecoles.corrigerCode(ecoleId, requete.code()));
  }

  @Operation(summary = "Suspendre une école",
      description = "CU15. Permission : ECOLE_GERER. Ses utilisateurs ne peuvent plus se "
          + "connecter et leurs sessions sont fermées aussitôt ; ses données sont conservées. "
          + "Sans effet sur une école déjà suspendue.")
  @ApiResponse(responseCode = "200", description = "École suspendue",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "MOTIF_OBLIGATOIRE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecoles/{ecoleId}/suspension")
  EcoleReponse suspendre(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Valid @RequestBody SuspensionRequete requete) {
    return EcoleReponse.de(ecoles.suspendre(ecoleId, requete.motif()));
  }

  @Operation(summary = "Réactiver une école",
      description = "CU15. Permission : ECOLE_GERER. Ses utilisateurs peuvent de nouveau se "
          + "connecter. Sans effet sur une école active.")
  @ApiResponse(responseCode = "200", description = "École active",
      content = @Content(schema = @Schema(implementation = EcoleReponse.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecoles/{ecoleId}/reactivation")
  EcoleReponse reactiver(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId) {
    return EcoleReponse.de(ecoles.reactiver(ecoleId));
  }

  @Operation(summary = "Fiche d'une école (console)",
      description = "CU15. Permission : ECOLE_GERER. Informations, administrateurs (0045), "
          + "utilisation (comptes, connexions des 30 derniers jours) et historique des actions "
          + "ECOLE_*. Des volumes seulement (BNF13) : délibérations par statut, octets des PV "
          + "stockés. sourcesEnAttente est désormais vide.")
  @ApiResponse(responseCode = "200", description = "Fiche",
      content = @Content(schema = @Schema(implementation = VuesEcole.FicheEcole.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/ecoles/{ecoleId}/fiche")
  VuesEcole.FicheEcole fiche(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId) {
    return ecoles.fiche(ecoleId);
  }

  @Operation(summary = "Inviter un administrateur de l'école",
      description = "Décision 0045. Permission : ECOLE_GERER. Rôle « Administrateur d'école » "
          + "sur toute l'école, à tout moment. Adresse libre : compte de l'école créé, lien "
          + "d'activation de 72 h. Adresse d'un compte d'une autre école : invitation de 7 jours, "
          + "l'identité du compte ne change pas.")
  @ApiResponse(responseCode = "201", description = "Administrateur invité",
      content = @Content(schema = @Schema(implementation = VuesEcole.Administrateur.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "EMAIL_DEJA_UTILISE (adresse de la "
      + "plateforme), COMPTE_DEJA_DANS_L_ECOLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecoles/{ecoleId}/administrateurs")
  ResponseEntity<VuesEcole.Administrateur> inviterAdministrateur(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Valid @RequestBody AdministrateurRequete requete) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ecoles.inviterAdministrateur(ecoleId, nouvel(requete)));
  }

  @Operation(summary = "Remplacer un administrateur en attente",
      description = "Décision 0045. Permission : ECOLE_GERER. Seulement s'il n'a pas encore "
          + "rejoint l'école (compte jamais activé, invitation non acceptée) : mauvaise adresse, "
          + "lien jamais ouvert. Adresse libre ou inchangée : le compte prend la nouvelle "
          + "identité et un nouveau lien ; l'ancien ne vaut plus. Adresse d'un autre compte : "
          + "le compte en attente est supprimé (ou l'invitation retirée) et ce compte est "
          + "invité. La réponse donne le nouvel administrateur.")
  @ApiResponse(responseCode = "200", description = "Administrateur remplacé",
      content = @Content(schema = @Schema(implementation = VuesEcole.Administrateur.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : école, ou compte "
      + "qui n'en est pas administrateur",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "ADMINISTRATEUR_DEJA_ACTIF, "
      + "EMAIL_DEJA_UTILISE, COMPTE_DEJA_DANS_L_ECOLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "COMPTE_PARTAGE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/ecoles/{ecoleId}/administrateurs/{utilisateurId}")
  VuesEcole.Administrateur remplacerAdministrateur(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Parameter(description = "Identifiant du compte à remplacer", example = "12")
          @PathVariable Long utilisateurId,
      @Valid @RequestBody AdministrateurRequete requete) {
    return ecoles.remplacerAdministrateur(ecoleId, utilisateurId, nouvel(requete));
  }

  @Operation(summary = "Renvoyer le lien d'un administrateur en attente",
      description = "Décision 0045. Permission : ECOLE_GERER. Lien d'activation (72 h) ou "
          + "d'invitation (7 jours) ; les liens précédents ne valent plus.")
  @ApiResponse(responseCode = "200", description = "Lien renvoyé",
      content = @Content(schema = @Schema(implementation = VuesEcole.Administrateur.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "ADMINISTRATEUR_DEJA_ACTIF",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/ecoles/{ecoleId}/administrateurs/{utilisateurId}/lien")
  VuesEcole.Administrateur renvoyerLienAdministrateur(
      @Parameter(description = "Identifiant de l'école", example = "3")
          @PathVariable Long ecoleId,
      @Parameter(description = "Identifiant de l'administrateur", example = "12")
          @PathVariable Long utilisateurId) {
    return ecoles.renvoyerLienAdministrateur(ecoleId, utilisateurId);
  }

  private static VuesEcole.NouvelAdministrateur nouvel(AdministrateurRequete requete) {
    return new VuesEcole.NouvelAdministrateur(requete.email(), requete.prenom(), requete.nom());
  }

  @Operation(summary = "Tableau de bord de la plateforme",
      description = "CU15. Permission : ECOLE_GERER. Écoles par statut, et pour chaque école : "
          + "comptes et connexions réussies par mois. Des volumes seulement (BNF13).")
  @ApiResponse(responseCode = "200", description = "Utilisation",
      content = @Content(schema = @Schema(
          implementation = VuesEcole.UtilisationPlateforme.class)))
  @ApiResponse(responseCode = "401", description = REFUS_401,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = REFUS_403,
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "NOMBRE_DE_MOIS_INVALIDE (1 à 24)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/plateforme/utilisation")
  VuesEcole.UtilisationPlateforme utilisation(
      @Parameter(description = "Mois couverts, mois en cours compris", example = "6")
          @RequestParam(defaultValue = "6") int mois) {
    return ecoles.utilisationPlateforme(mois);
  }
}
