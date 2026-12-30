package com.delibera.recherche.service;

import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.domaine.StatutReclamation;
import com.delibera.securite.service.StatutCompte;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Recherche globale (décision 0050) : chaque rubrique suit la permission et le périmètre de la
 * liste dont elle vient ; une rubrique sans permission reste vide.
 */
public interface RechercheService {

  /** Résultats par rubrique, au plus en nombre. */
  int MAX_PAR_RUBRIQUE = 5;

  /** Texte trop court en deçà : rien n'est cherché. */
  int LONGUEUR_MIN = 2;

  /**
   * Cherche le texte dans l'école active. Un compte de la plateforme (sans école) est refusé.
   *
   * @param texte texte saisi ; moins de {@value #LONGUEUR_MIN} caractères : résultats vides
   */
  @PreAuthorize("isAuthenticated()")
  Resultats rechercher(String texte);

  @Schema(description = "Résultats par rubrique ; une rubrique sans permission est vide")
  record Resultats(
      List<EtudiantTrouve> etudiants,
      List<DeliberationTrouvee> deliberations,
      List<CompteTrouve> comptes,
      List<ReclamationTrouvee> reclamations) {

    public static Resultats vides() {
      return new Resultats(List.of(), List.of(), List.of(), List.of());
    }
  }

  @Schema(description = "Étudiant (DOSSIER_CONSULTER), avec son dossier le plus récent parmi "
      + "les délibérations visibles")
  record EtudiantTrouve(
      @Schema(example = "301") Long id,
      @Schema(example = "ETU-0001") String matricule,
      @Schema(example = "Alice Exemple") String nomComplet,
      @Schema(description = "Délibération du dossier ; nulle sans dossier visible",
          nullable = true, example = "12") Long deliberationId,
      @Schema(description = "Situation en vigueur ; nulle sans dossier visible",
          nullable = true, example = "4501") Long situationId,
      @Schema(nullable = true, example = "2026-2027") String anneeCode,
      @Schema(nullable = true, example = "ING1") String niveauCode) {}

  @Schema(description = "Délibération visible (périmètre et jurys de l'utilisateur)")
  record DeliberationTrouvee(
      @Schema(example = "12") Long id,
      @Schema(example = "2026-2027") String anneeCode,
      @Schema(example = "ING1") String niveauCode,
      @Schema(example = "Cycle ingénieur") String cycleLibelle,
      StatutDeliberation statut) {}

  @Schema(description = "Compte de l'école (UTILISATEUR_GERER)")
  record CompteTrouve(
      @Schema(example = "41") Long id,
      @Schema(example = "Awa Ndongo") String nomComplet,
      @Schema(example = "a.ndongo@ecole.test") String email,
      StatutCompte statut) {}

  @Schema(description = "Réclamation (RECLAMATION_TRAITER ou REOUVERTURE_AUTORISER sur la "
      + "délibération)")
  record ReclamationTrouvee(
      @Schema(example = "88") Long id,
      @Schema(example = "REC-2026-0007") String numero,
      @Schema(example = "12") Long deliberationId,
      @Schema(example = "ETU-0001") String matricule,
      @Schema(example = "Alice Exemple") String nomComplet,
      StatutReclamation statut,
      @Schema(example = "2026-2027") String anneeCode,
      @Schema(example = "ING1") String niveauCode) {}
}
