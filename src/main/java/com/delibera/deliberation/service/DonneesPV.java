package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.securite.domaine.QualiteJury;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Données du PV d'une délibération, préparées par M7 pour M8 (décision 0019) : M8 les met en
 * page sans recalcul (SPEC M8, section 5).
 */
@Schema(description = "Données du PV d'une délibération")
public record DonneesPV(
    Long deliberationId,
    String annee,
    String niveau,
    String niveauLibelle,
    String cycle,
    LocalDateTime dateSeance,
    LocalDateTime dateCloture,
    LocalDate datePublication,
    @Schema(description = "Version du jeu de paramètres figé") int parametresVersion,
    List<Regle> regles,
    List<Membre> jury,
    @Schema(description = "Effectif par résultat retenu") Map<EtatDecision, Integer> synthese,
    @Schema(description = "Résultats retenus, par ordre alphabétique") List<Resultat>
        resultats,
    @Schema(description = "Annexe : décisions du jury") List<Decision> decisions,
    @Schema(description = "Annexe : relèvements de notes") List<Relevement> relevements,
    @Schema(description = "Annexe : réouvertures (CU14)") List<Reouverture> reouvertures) {

  /** Règle figée appliquée, avec ses conditions lisibles (seuil et seuil limite). */
  public record Regle(String code, int version, String libelle, String filiere,
      String specialite, List<String> conditions) {}

  /** Membre du jury. */
  public record Membre(String nomComplet, QualiteJury qualite) {}

  /**
   * Résultat retenu d'un étudiant ; {@code modifie} signale une décision du jury différente de
   * la proposition ou un relèvement (astérisque du PV).
   */
  public record Resultat(String matricule, String nom, String prenom, String filiere,
      int creditsAnnuels, int creditsCumules, int detteTotale, BigDecimal moyenne,
      EtatDecision proposition, EtatDecision resultat, boolean modifie, int version) {}

  /** Décision du jury, avec la proposition d'origine et le motif. */
  public record Decision(String matricule, String nom, String prenom, EtatDecision proposition,
      EtatDecision decision, String motif, List<String> uesExigees, String auteur,
      LocalDateTime date) {}

  /** Réouverture autorisée par le président, sur une réclamation. */
  public record Reouverture(LocalDateTime date, String autoriseePar, String reclamation,
      String matricule, String motif) {}

  /** Relèvement d'une note. */
  public record Relevement(String matricule, String nom, String prenom, String ec,
      BigDecimal avant, BigDecimal apres, String motif, String auteur, LocalDateTime date) {}
}
