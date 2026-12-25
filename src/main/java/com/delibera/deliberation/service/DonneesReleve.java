package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.domaine.StatutDeliberation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Données du relevé de situation d'un étudiant, préparées par M7 pour M8 (décision 0027) : une
 * version de sa situation, sans recalcul. Ni motif du jury, ni options, ni relèvements : le relevé
 * est remis à l'étudiant.
 *
 * @param creditsReputes part des crédits cumulés réputée acquise (décision 0040)
 * @param decision décision du jury sur cette version ; nulle s'il n'a pas statué
 * @param reclamation réclamation dont la réouverture a produit cette version ; nulle sinon
 */
public record DonneesReleve(
    Long deliberationId,
    StatutDeliberation statut,
    String annee,
    String niveau,
    String niveauLibelle,
    String cycle,
    String matricule,
    String nom,
    String prenom,
    String filiere,
    String specialite,
    int version,
    boolean enVigueur,
    LocalDateTime dateCalcul,
    int creditsAnnuels,
    int creditsCumules,
    int creditsReputes,
    int detteTotale,
    BigDecimal moyenne,
    EtatDecision etatPropose,
    EtatDecision etatRetenu,
    Decision decision,
    List<Semestre> semestres,
    List<Dette> dettes,
    Reclamation reclamation) {

  /** Décision du jury : état, date, UE exigées pour un admis sous condition. */
  public record Decision(EtatDecision etat, LocalDateTime date, List<String> uesExigees) {}

  /** UE d'un semestre, dans l'ordre du semestre. */
  public record Semestre(String libelle, int rang, List<UE> ues) {}

  /** Résultat d'une UE. */
  public record UE(String code, String libelle, int credits, int creditsAcquis,
      BigDecimal moyenne, ResultatUE resultat) {}

  /** Résultat lisible d'une UE. */
  public enum ResultatUE {
    VALIDEE,
    /** Non validée, mais des EC capitalisés apportent des crédits. */
    PARTIELLE,
    NON_VALIDEE,
    /** Des notes manquent. */
    INCOMPLETE
  }

  /** EC dû, avec son origine. */
  public record Dette(String ec, String libelle, int credits, String niveauOrigine,
      String anneeOrigine) {}

  /** Réclamation à l'origine de la version. */
  public record Reclamation(String numero, String objet, String issue) {}
}
