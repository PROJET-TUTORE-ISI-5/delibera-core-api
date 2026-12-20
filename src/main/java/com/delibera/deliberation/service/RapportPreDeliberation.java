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
    @Schema(description = "Paramètres et règles figés par ce lancement (le premier)")
        boolean figee) {

  /** Étudiant sans règle applicable. */
  public record EtudiantSansRegle(Long inscriptionAnnuelleId, String matricule, String nom,
      String prenom) {}
}
