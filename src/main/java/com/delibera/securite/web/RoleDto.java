package com.delibera.securite.web;

import com.delibera.securite.service.PermissionVue;
import com.delibera.securite.service.RoleVue;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** DTO des rôles et des permissions (CU16). */
final class RoleDto {

  private RoleDto() {}

  @Schema(description = "Rôle : prédéfini (lecture seule, duplicable) ou de l'école")
  record RoleReponse(
      @Schema(description = "Identifiant", example = "52") Long id,
      @Schema(description = "Code, en majuscules", example = "RESPONSABLE_SCOLARITE") String code,
      @Schema(description = "Libellé", example = "Responsable de la scolarité") String libelle,
      @Schema(description = "Vrai pour un rôle prédéfini", example = "false") boolean predefini,
      @ArraySchema(arraySchema = @Schema(description = "Codes des permissions accordées"),
          schema = @Schema(example = "DONNEES_IMPORTER")) List<String> permissions) {

    static RoleReponse de(RoleVue role) {
      return new RoleReponse(role.id(), role.code(), role.libelle(), role.predefini(),
          role.permissions());
    }
  }

  @Schema(description = "Création d'un rôle personnalisé")
  record CreerRoleRequete(
      @Schema(description = "Code unique dans l'école, mis en majuscules",
          example = "RESPONSABLE_SCOLARITE")
          @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 40, message = "Le code compte 40 caractères au plus.") String code,
      @Schema(description = "Libellé", example = "Responsable de la scolarité")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 100, message = "Le libellé compte 100 caractères au plus.") String libelle,
      @ArraySchema(arraySchema = @Schema(description = "Codes des permissions à accorder ; "
          + "ECOLE_GERER est refusée"), schema = @Schema(example = "DONNEES_IMPORTER"))
          @NotNull(message = "La liste des permissions est obligatoire (vide permise).")
          List<String> permissions) {}

  @Schema(description = "Nouveau libellé et nouvelles permissions d'un rôle de l'école ; le "
      + "code ne change pas")
  record ModifierRoleRequete(
      @Schema(description = "Libellé", example = "Responsable de la scolarité")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 100, message = "Le libellé compte 100 caractères au plus.") String libelle,
      @ArraySchema(arraySchema = @Schema(description = "Codes des permissions, qui remplacent "
          + "les actuelles"), schema = @Schema(example = "STATS_CONSULTER"))
          @NotNull(message = "La liste des permissions est obligatoire (vide permise).")
          List<String> permissions) {}

  @Schema(description = "Copie d'un rôle dans l'école")
  record DupliquerRoleRequete(
      @Schema(description = "Code de la copie", example = "AUDITEUR_EXTERNE")
          @NotBlank(message = "Le code est obligatoire.")
          @Size(max = 40, message = "Le code compte 40 caractères au plus.") String code,
      @Schema(description = "Libellé de la copie", example = "Auditeur externe")
          @NotBlank(message = "Le libellé est obligatoire.")
          @Size(max = 100, message = "Le libellé compte 100 caractères au plus.")
          String libelle) {}

  @Schema(description = "Permission élémentaire (cahier d'analyse §3.5)")
  record PermissionReponse(
      @Schema(description = "Code", example = "DONNEES_IMPORTER") String code,
      @Schema(description = "Libellé", example = "Importer les données") String libelle,
      @Schema(description = "Module concerné", example = "M5") String module) {

    static PermissionReponse de(PermissionVue permission) {
      return new PermissionReponse(permission.code(), permission.libelle(),
          permission.module());
    }
  }
}
