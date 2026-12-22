package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Résultats retenus d'une délibération, pour les statistiques de M8 (décisions 0028 et 0031) :
 * la décision du jury, sinon la proposition, de chaque situation en vigueur.
 *
 * @param president nom complet du président du jury ; nul sans président
 * @param seuils seuils des conditions sur les crédits annuels des règles figées, sans doublon
 */
public record ResultatsDeliberation(Long id, Long cycleId, Long niveauId, String annee,
    String niveau, String niveauLibelle, StatutDeliberation statut, String president,
    LocalDateTime dateCloture, List<Seuil> seuils, List<Resultat> resultats) {

  /** Seuil d'une condition sur les crédits annuels, et son seuil limite (nul sans marge). */
  public record Seuil(BigDecimal seuil, BigDecimal seuilLimite) {}

  /**
   * Résultat retenu d'un étudiant.
   *
   * @param motif motif de la décision du jury ; nul sans décision
   * @param creditsSessionNormale crédits annuels sans les notes de rattrapage ; nuls pour une
   *     situation calculée avant la décision 0031
   * @param relevements notes d'EC relevées par le jury pour cet étudiant
   */
  public record Resultat(String matricule, String nom, String prenom, Long filiereId,
      String filiere, EtatDecision proposition, EtatDecision retenu, boolean decisionJury,
      String motif, int creditsAnnuels, Integer creditsSessionNormale, int relevements,
      List<Ue> ues) {}

  /**
   * Résultat d'une UE de la situation.
   *
   * @param valideeSessionNormale nul pour une situation calculée avant la décision 0031
   * @param presenteeRattrapage nul pour une situation calculée avant la décision 0031
   */
  public record Ue(Long maquetteId, String code, String libelle, String niveau, int credits,
      boolean validee, Boolean valideeSessionNormale, Boolean presenteeRattrapage) {}
}
