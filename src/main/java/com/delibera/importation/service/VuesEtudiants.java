package com.delibera.importation.service;

import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.StatutInscription;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** Vues des étudiants et de leurs inscriptions : les entités ne sortent pas du service. */
public final class VuesEtudiants {

  private VuesEtudiants() {}

  @Schema(description = "Étudiant de l'école")
  public record EtudiantVue(
      @Schema(example = "301") Long id,
      @Schema(example = "ETU-0001") String matricule,
      @Schema(example = "Exemple") String nom,
      @Schema(example = "Alice") String prenom,
      @Schema(description = "Prénom puis nom", example = "Alice Exemple") String nomComplet,
      @Schema(description = "Import qui a créé l'étudiant ; nul pour une saisie",
          example = "1001") Long importId) {

    static EtudiantVue de(Etudiant etudiant) {
      return new EtudiantVue(etudiant.getId(), etudiant.getMatricule(), etudiant.getNom(),
          etudiant.getPrenom(), etudiant.getNomComplet(), etudiant.getImportId());
    }
  }

  @Schema(description = "Inscription annuelle : place de l'étudiant dans l'année")
  public record InscriptionVue(
      @Schema(example = "401") Long id,
      EtudiantVue etudiant,
      @Schema(example = "51") Long anneeId,
      @Schema(example = "2026-2027") String anneeCode,
      @Schema(example = "11") Long niveauId,
      @Schema(example = "ING1") String niveauCode,
      @Schema(example = "21") Long filiereId,
      @Schema(example = "TC") String filiereCode,
      @Schema(nullable = true) Long specialiteId,
      @Schema(nullable = true) String specialiteCode,
      @Schema(nullable = true, example = "31") Long classeId,
      @Schema(nullable = true, example = "ING1-A") String classeLibelle,
      StatutInscription statut,
      @Schema(nullable = true, example = "2026-10-01") LocalDate dateInscription,
      @Schema(description = "Import qui a créé l'inscription ; nul pour une saisie",
          example = "1001") Long importId) {

    static InscriptionVue de(InscriptionAnnuelle inscription) {
      var specialite = inscription.getSpecialite();
      var classe = inscription.getClasse();
      return new InscriptionVue(inscription.getId(), EtudiantVue.de(inscription.getEtudiant()),
          inscription.getAnneeAcademique().getId(), inscription.getAnneeAcademique().getCode(),
          inscription.getNiveau().getId(), inscription.getNiveau().getCode(),
          inscription.getFiliere().getId(), inscription.getFiliere().getCode(),
          specialite == null ? null : specialite.getId(),
          specialite == null ? null : specialite.getCode(),
          classe == null ? null : classe.getId(), classe == null ? null : classe.getLibelle(),
          inscription.getStatut(), inscription.getDateInscription(), inscription.getImportId());
    }
  }

  @Schema(description = "Fiche d'un étudiant, avec ses inscriptions, les plus récentes d'abord")
  public record FicheEtudiant(EtudiantVue etudiant, List<InscriptionVue> inscriptions) {

    public FicheEtudiant {
      inscriptions = List.copyOf(inscriptions);
    }
  }
}
