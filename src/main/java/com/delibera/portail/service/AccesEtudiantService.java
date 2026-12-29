package com.delibera.portail.service;

import com.delibera.documents.service.FichierDocument;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Codes d'activation du portail étudiant (décision 0048). Permission
 * {@code ETUDIANT_ACCES_GERER}, sur le niveau des étudiants (A8).
 */
public interface AccesEtudiantService {

  /** Accès des étudiants inscrits dans le niveau cette année, par nom. */
  @PreAuthorize("hasAuthority('ETUDIANT_ACCES_GERER')")
  List<AccesEtudiantVue> lister(Long anneeId, Long niveauId);

  /**
   * Émet les codes d'un niveau et rend la feuille PDF à distribuer.
   *
   * @param tous {@code false} : seulement les étudiants sans accès ou au code expiré ;
   *     {@code true} : tous, les codes en attente sont remplacés
   * @throws com.delibera.commun.erreur.RegleMetierException {@code AUCUN_CODE_A_EMETTRE}
   */
  @PreAuthorize("hasAuthority('ETUDIANT_ACCES_GERER')")
  FichierDocument emettreCodes(Long anneeId, Long niveauId, boolean tous);

  /** Émet un code pour un étudiant : première remise ou mot de passe oublié. */
  @PreAuthorize("hasAuthority('ETUDIANT_ACCES_GERER')")
  CodeAccesEmis emettreCode(Long etudiantId);
}
