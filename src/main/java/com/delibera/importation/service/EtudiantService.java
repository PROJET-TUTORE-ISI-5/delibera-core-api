package com.delibera.importation.service;

import com.delibera.importation.service.VuesEtudiants.EtudiantVue;
import com.delibera.importation.service.VuesEtudiants.FicheEtudiant;
import com.delibera.importation.service.VuesEtudiants.InscriptionVue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/** Consultation des étudiants et des inscriptions annuelles importés (SPEC M5, section 9). */
public interface EtudiantService {

  /**
   * Étudiants de l'école, filtrés sur le matricule, le nom ou le prénom.
   *
   * @param texte texte cherché, sans casse ; nul ou vide pour tous
   */
  @PreAuthorize("hasAuthority('DOSSIER_CONSULTER')")
  Page<EtudiantVue> rechercher(String texte, Pageable page);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException étudiant inconnu */
  @PreAuthorize("hasAuthority('DOSSIER_CONSULTER')")
  FicheEtudiant lire(Long etudiantId);

  /**
   * Population d'une année et d'un niveau. A8 : {@code DOSSIER_CONSULTER} sur le niveau.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException année ou niveau inconnus
   * @throws com.delibera.commun.erreur.AccesRefuseException niveau hors du périmètre
   */
  @PreAuthorize("hasAuthority('DOSSIER_CONSULTER')")
  Page<InscriptionVue> inscriptions(Long anneeId, Long niveauId, Pageable page);
}
