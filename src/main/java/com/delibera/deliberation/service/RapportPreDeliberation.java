package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

/** Résultat d'un lancement de la pré-délibération (CU04, A1). */
@Schema(description = "Résultat de la pré-délibération")
public record RapportPreDeliberation(
    @Schema(description = "Situations calculées et enregistrées") int situations,
    @Schema(description = "Nombre de propositions par état") Map<EtatDecision, Integer> parEtat,
    @Schema(description = "Dossiers incomplets (notes manquantes)") int incompletes,
    @Schema(description = "Étudiants qu'aucune règle figée ne couvre : dossiers bloqués, sans "
        + "situation") List<EtudiantSansRegle> sansRegle,
    @Schema(description = "Ce lancement retient de nouvelles versions des paramètres ou des "
        + "règles (premier lancement, ou versions changées depuis) ; elles ne sont figées qu'à "
        + "l'ouverture de la séance (décision 0041)") boolean figee,
    @Schema(description = "Reprises (motif DETTE) rattachées à leur dette par ce lancement")
        int reprisesRattachees,
    @Schema(description = "Reprises sans dette connue (dette d'avant Delibera, ou délibération "
        + "antérieure pas encore clôturée) : calculées, sans lien à une dette")
        List<RepriseSansDette> reprisesSansDette) {

  /** Reprise d'un EC sans dette connue. */
  public record RepriseSansDette(Long inscriptionAnnuelleId, String matricule, String nom,
      String prenom, String ec) {}

  /** Étudiant sans règle applicable. */
  public record EtudiantSansRegle(Long inscriptionAnnuelleId, String matricule, String nom,
      String prenom) {}
}
