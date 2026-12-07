package com.delibera.securite.web;

import static com.delibera.securite.web.DocumentationSecurite.PROBLEME;
import static com.delibera.securite.web.DocumentationSecurite.TAG;
import static com.delibera.securite.web.DocumentationSecurite.TAG_DESCRIPTION;

import com.delibera.securite.service.RoleService;
import com.delibera.securite.web.RoleDto.CreerRoleRequete;
import com.delibera.securite.web.RoleDto.DupliquerRoleRequete;
import com.delibera.securite.web.RoleDto.ModifierRoleRequete;
import com.delibera.securite.web.RoleDto.PermissionReponse;
import com.delibera.securite.web.RoleDto.RoleReponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Rôles et permissions de l'école (CU16). L'école est celle du jeton. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = TAG, description = TAG_DESCRIPTION)
class RoleController {

  private final RoleService roles;

  RoleController(RoleService roles) {
    this.roles = roles;
  }

  @Operation(
      summary = "Lister les rôles de l'école",
      description = "CU16 (matrice des rôles et des permissions) et CU12 (choix du rôle d'une "
          + "affectation). Permission : ROLE_GERER ou UTILISATEUR_GERER. Rôles prédéfinis "
          + "(lecture seule), puis rôles de l'école ; le rôle de la plateforme n'est jamais "
          + "montré.")
  @ApiResponse(responseCode = "200", description = "Rôles visibles par l'école",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = RoleReponse.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403",
      description = "ACCES_REFUSE : permissions ROLE_GERER et UTILISATEUR_GERER absentes",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/roles")
  List<RoleReponse> lister() {
    return roles.lister().stream().map(RoleReponse::de).toList();
  }

  @Operation(
      summary = "Créer un rôle personnalisé",
      description = "CU16. Permission : ROLE_GERER. Le code est mis en majuscules ; il ne peut "
          + "reprendre ni celui d'un rôle de l'école, ni celui d'un rôle prédéfini. "
          + "ECOLE_GERER n'est jamais accordée à une école.")
  @ApiResponse(responseCode = "201", description = "Rôle créé",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI du rôle créé"),
      content = @Content(schema = @Schema(implementation = RoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission ROLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "CODE_ROLE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422",
      description = "PERMISSION_INCONNUE ou PERMISSION_RESERVEE_PLATEFORME (ECOLE_GERER)",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/roles")
  ResponseEntity<RoleReponse> creer(@Valid @RequestBody CreerRoleRequete requete) {
    return cree(RoleReponse.de(
        roles.creer(requete.code(), requete.libelle(), requete.permissions())));
  }

  @Operation(
      summary = "Modifier un rôle de l'école",
      description = "CU16. Permission : ROLE_GERER. Remplace le libellé et les permissions ; le "
          + "code ne change pas. Les comptes qui portent le rôle en bénéficient dès leur "
          + "requête suivante. Un rôle prédéfini ne se modifie pas : dupliquez-le.")
  @ApiResponse(responseCode = "200", description = "Rôle modifié",
      content = @Content(schema = @Schema(implementation = RoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission ROLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : rôle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ROLE_PREDEFINI_NON_MODIFIABLE, "
      + "PERMISSION_INCONNUE ou PERMISSION_RESERVEE_PLATEFORME",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PutMapping("/roles/{roleId}")
  RoleReponse modifier(
      @Parameter(description = "Identifiant du rôle", example = "52") @PathVariable Long roleId,
      @Valid @RequestBody ModifierRoleRequete requete) {
    return RoleReponse.de(roles.modifier(roleId, requete.libelle(), requete.permissions()));
  }

  @Operation(
      summary = "Supprimer un rôle de l'école",
      description = "CU16. Permission : ROLE_GERER. Refusé pour un rôle prédéfini ou encore "
          + "attribué à un compte (même par une affectation échue).")
  @ApiResponse(responseCode = "204", description = "Rôle supprimé")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission ROLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : rôle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "ROLE_ATTRIBUE : rôle encore attribué",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "422", description = "ROLE_PREDEFINI_NON_MODIFIABLE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @DeleteMapping("/roles/{roleId}")
  ResponseEntity<Void> supprimer(
      @Parameter(description = "Identifiant du rôle", example = "52")
          @PathVariable Long roleId) {
    roles.supprimer(roleId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary = "Dupliquer un rôle",
      description = "CU16. Permission : ROLE_GERER. Crée dans l'école une copie d'un rôle "
          + "prédéfini ou de l'école, avec ses permissions.")
  @ApiResponse(responseCode = "201", description = "Copie créée",
      headers = @Header(name = HttpHeaders.LOCATION, description = "URI de la copie"),
      content = @Content(schema = @Schema(implementation = RoleReponse.class)))
  @ApiResponse(responseCode = "400", description = "Données invalides",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission ROLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404",
      description = "RESSOURCE_INTROUVABLE : rôle inconnu dans l'école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "409", description = "CODE_ROLE_DEJA_UTILISE",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/roles/{roleId}/duplication")
  ResponseEntity<RoleReponse> dupliquer(
      @Parameter(description = "Identifiant du rôle à copier", example = "3")
          @PathVariable Long roleId,
      @Valid @RequestBody DupliquerRoleRequete requete) {
    RoleReponse copie =
        RoleReponse.de(roles.dupliquer(roleId, requete.code(), requete.libelle()));
    URI emplacement = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/api/v1/roles/{id}").buildAndExpand(copie.id()).toUri();
    return ResponseEntity.created(emplacement).body(copie);
  }

  @Operation(
      summary = "Lister les permissions proposées aux écoles",
      description = "CU16 (colonnes de la matrice). Permission : ROLE_GERER. ECOLE_GERER, "
          + "réservée à la plateforme, n'est pas proposée.")
  @ApiResponse(responseCode = "200", description = "Permissions, par module",
      content = @Content(array = @ArraySchema(
          schema = @Schema(implementation = PermissionReponse.class))))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : permission ROLE_GERER absente",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/permissions")
  List<PermissionReponse> listerPermissions() {
    return roles.listerPermissions().stream().map(PermissionReponse::de).toList();
  }

  private static ResponseEntity<RoleReponse> cree(RoleReponse role) {
    URI emplacement = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}").buildAndExpand(role.id()).toUri();
    return ResponseEntity.created(emplacement).body(role);
  }
}
