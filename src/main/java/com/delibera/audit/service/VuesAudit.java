package com.delibera.audit.service;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.JsonNode;

/** Filtre et vues de la consultation du journal (CU11). Instants en UTC. */
public final class VuesAudit {

  private VuesAudit() {}

  /**
   * Filtre du journal. Les dates sont des jours du fuseau de l'école, bornes comprises.
   *
   * @param texte cherché dans l'objet et le motif, sans tenir compte de la casse ni des accents
   */
  @Schema(description = "Filtre du journal ; un critère absent est ignoré")
  public record FiltreAudit(
      @Schema(description = "Premier jour, dans le fuseau de l'école", example = "2026-07-01")
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
      @Schema(description = "Dernier jour compris", example = "2026-07-31")
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
      @Schema(description = "Auteur", example = "1201") Long utilisateurId,
      @Schema(description = "Code exact de l'action", example = "DECISION_JURY") String action,
      @Schema(description = "Entité visée", example = "Deliberation") String entite,
      @Schema(description = "Identifiant de l'objet visé", example = "3401") Long entiteId,
      @Schema(description = "Délibération concernée", example = "3401") Long deliberationId,
      @Schema(description = "Texte cherché dans l'objet et le motif", example = "sji24-0157")
          String texte,
      @Schema(description = "Catégorie d'action (décision 0035) : codes du catalogue de cette "
          + "catégorie ; AUTRE : tout code hors des trois autres", example = "DELIBERATION")
          CategorieAction categorie) {

    /** Aucun critère. */
    public static FiltreAudit vide() {
      return new FiltreAudit(null, null, null, null, null, null, null, null, null);
    }
  }

  @Schema(description = "Action du journal, pour le filtre et les badges")
  public record ActionVue(
      @Schema(example = "DECISION_JURY") String code,
      @Schema(example = "Décision du jury") String libelle,
      CategorieAction categorie) {}

  @Schema(description = "Entrée du journal")
  public record EntreeAudit(
      @Schema(example = "88001") Long id,
      @Schema(description = "Date de l'action (UTC)") Instant dateAction,
      @Schema(example = "1201") Long utilisateurId,
      @Schema(description = "Prénom et nom de l'auteur ; absent sans auteur identifié",
          example = "Paul NGONO") String auteur,
      @Schema(example = "196.168.12.4") String adresseIp,
      @Schema(example = "DECISION_JURY") String action,
      @Schema(example = "Décision du jury") String libelleAction,
      CategorieAction categorieAction,
      @Schema(example = "SituationAcademique") String entite,
      @Schema(example = "5501") Long entiteId,
      @Schema(example = "3401") Long deliberationId,
      @Schema(example = "SJI24-0157 · NGONO Paul : Sous condition → Admis") String resume,
      @Schema(example = "Assiduité et progression") String motif) {}

  @Schema(description = "Détail d'une entrée, avec l'historique de l'objet visé")
  public record DetailEntreeAudit(
      EntreeAudit entree,
      @Schema(description = "État avant (JSON) ; absent pour une création")
          JsonNode ancienneValeur,
      @Schema(description = "État après (JSON) ; absent pour une suppression")
          JsonNode nouvelleValeur,
      @Schema(description = "Entrées du même objet, de la plus récente à la plus ancienne "
          + "(50 au plus)") List<EntreeAudit> historique) {}

  /** Classeur exporté. */
  public record FichierExport(String nom, byte[] contenu) {}
}
