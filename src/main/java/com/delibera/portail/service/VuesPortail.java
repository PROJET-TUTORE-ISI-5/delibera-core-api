package com.delibera.portail.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutReclamation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Vues du portail étudiant (décision 0048, lot 2). */
public final class VuesPortail {

  private VuesPortail() {}

  /** État de publication des résultats d'une année. */
  public enum Publication {
    /** Pas encore publiés (ou pas de délibération) : rien n'est visible. */
    NON_PUBLIE,
    /** Publiés. */
    PUBLIE,
    /** Publiés puis rouverts après une réclamation : en cours de révision, rien n'est visible. */
    EN_REVISION
  }

  /** Une année du parcours, la plus récente d'abord. */
  public record AnneeEtudiant(Long inscriptionAnnuelleId, String annee, String niveau,
      String niveauLibelle, String filiere, Publication publication, Resultat resultat) {}

  /**
   * Résultat publié : décision du jury, sinon proposition (décision 0019).
   *
   * @param finDelaiReclamation dernier jour de dépôt d'une réclamation
   * @param reclamationPossible le délai court encore
   */
  public record Resultat(Long deliberationId, Long situationId, EtatDecision etat,
      int creditsAnnuels, int creditsCumules, BigDecimal moyenne, LocalDate datePublication,
      LocalDate finDelaiReclamation, boolean reclamationPossible, List<ResultatEc> ecs) {}

  /** Note d'un EC : la note relevée par le jury si elle existe. */
  public record ResultatEc(Long resultatEcId, String code, String libelle, int credits,
      int creditsAcquis, BigDecimal note) {}

  /** UE ou EC à reprendre, d'après le dernier résultat publié. */
  public record DetteEtudiant(String ec, String libelle, int credits, String niveauOrigine,
      String anneeOrigine) {}

  /** Réclamation de l'étudiant et son suivi. */
  public record ReclamationEtudiant(Long id, String numero, String annee, String niveau,
      String ec, String objet, String motif, LocalDate dateDepot, StatutReclamation statut,
      String issue, LocalDateTime dateCloture) {}
}
