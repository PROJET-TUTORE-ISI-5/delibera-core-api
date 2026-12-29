package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.Reclamation;
import com.delibera.deliberation.domaine.StatutReclamation;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/** Réclamation, avec la demande de réouverture et son autorisation. */
@Schema(description = "Réclamation sur une délibération publiée")
public record ReclamationVue(
    Long id,
    String numero,
    Long deliberationId,
    Long inscriptionAnnuelleId,
    String matricule,
    String nom,
    String prenom,
    @Schema(description = "Résultat d'EC contesté ; nul si la réclamation porte sur la décision")
        Long resultatEcId,
    String ec,
    String objet,
    String motif,
    LocalDate dateDepot,
    StatutReclamation statut,
    String issue,
    LocalDateTime dateCloture,
    String enregistreePar,
    String motifDemande,
    LocalDateTime dateDemande,
    String demandeePar,
    String motifReouverture,
    LocalDateTime dateReouverture,
    String autoriseePar,
    @Schema(description = "Verrou optimiste") int verrou,
    @Schema(description = "Déposée par l'étudiant sur le portail (décision 0048)")
        boolean deposeeParEtudiant) {

  static ReclamationVue de(Reclamation r, Map<Long, String> noms) {
    var e = r.getInscriptionAnnuelle().getEtudiant();
    return new ReclamationVue(r.getId(), r.getNumero(), r.getDeliberation().getId(),
        r.getInscriptionAnnuelle().getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
        r.getResultatEC() == null ? null : r.getResultatEC().getId(),
        r.getResultatEC() == null ? null : r.getResultatEC().getEc().getCodeEC(),
        r.getObjet(), r.getMotif(), r.getDateDepot(), r.getStatut(), r.getIssue(),
        r.getDateCloture(), noms.get(r.getEnregistreePar()), r.getMotifDemande(),
        r.getDateDemande(), noms.get(r.getDemandeePar()), r.getMotifReouverture(),
        r.getDateReouverture(), noms.get(r.getAutoriseePar()), r.getVerrou(),
        r.isDeposeeParEtudiant());
  }
}
