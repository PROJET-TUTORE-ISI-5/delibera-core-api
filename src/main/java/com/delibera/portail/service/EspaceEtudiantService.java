package com.delibera.portail.service;

import com.delibera.documents.service.FichierDocument;
import com.delibera.portail.service.VuesPortail.AnneeEtudiant;
import com.delibera.portail.service.VuesPortail.DetteEtudiant;
import com.delibera.portail.service.VuesPortail.ReclamationEtudiant;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/** Espace de l'étudiant connecté (décision 0048). */
public interface EspaceEtudiantService {

  /** Identité de l'étudiant et de son école. */
  record Moi(Long etudiantId, String matricule, String nom, String prenom, Ecole ecole) {

    public record Ecole(String nom, String sigle, String code) {}
  }

  @PreAuthorize("hasAuthority('ETUDIANT')")
  Moi moi();

  /**
   * Années de l'étudiant, les plus récentes d'abord ; le résultat d'une année n'apparaît
   * qu'après sa publication, et disparaît pendant une réouverture.
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  List<AnneeEtudiant> parcours();

  /**
   * Relevé PDF d'un résultat publié de l'étudiant.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException situation d'un autre
   *     étudiant ou résultat non publié
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  FichierDocument releve(Long situationId);

  /** Dettes du dernier résultat publié ; vide sans résultat publié. */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  List<DetteEtudiant> dettes();

  /** Réclamations de l'étudiant, les plus récentes d'abord. */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  List<ReclamationEtudiant> reclamations();

  /**
   * Dépose une réclamation sur un résultat publié, pendant le délai.
   *
   * @param resultatEcId EC contesté ; nul pour la décision
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RECLAMATION_INVALIDE},
   *     {@code RECLAMATION_HORS_DELAI}
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  ReclamationEtudiant deposer(Long situationId, Long resultatEcId, String objet, String motif);
}
