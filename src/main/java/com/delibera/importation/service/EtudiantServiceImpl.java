package com.delibera.importation.service;

import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.repository.EtudiantRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.service.VuesEtudiants.EtudiantVue;
import com.delibera.importation.service.VuesEtudiants.FicheEtudiant;
import com.delibera.importation.service.VuesEtudiants.InscriptionVue;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class EtudiantServiceImpl implements EtudiantService {

  static final String DOSSIER_CONSULTER = "DOSSIER_CONSULTER";

  private final EtudiantRepository etudiants;
  private final InscriptionAnnuelleRepository inscriptions;
  private final ReferentielService referentiel;
  private final ControleAccesService acces;

  EtudiantServiceImpl(EtudiantRepository etudiants, InscriptionAnnuelleRepository inscriptions,
      ReferentielService referentiel, ControleAccesService acces) {
    this.etudiants = etudiants;
    this.inscriptions = inscriptions;
    this.referentiel = referentiel;
    this.acces = acces;
  }

  @Override
  public Page<EtudiantVue> rechercher(String texte, Pageable page) {
    String filtre = texte == null || texte.isBlank() ? null : texte.strip();
    return etudiants.rechercher(filtre, page).map(EtudiantVue::de);
  }

  @Override
  public FicheEtudiant lire(Long etudiantId) {
    EtudiantVue etudiant = etudiants.findById(etudiantId)
        .filter(e -> e.appartientA(ecoleCourante()))
        .map(EtudiantVue::de)
        .orElseThrow(() -> new RessourceIntrouvableException("Étudiant", etudiantId));
    return new FicheEtudiant(etudiant,
        inscriptions.findByEtudiantIdOrderByAnneeAcademiqueDateDebutDesc(etudiantId).stream()
            .map(InscriptionVue::de).toList());
  }

  @Override
  public Page<InscriptionVue> inscriptions(Long anneeId, Long niveauId, Pageable page) {
    if (!referentiel.anneeParId(anneeId).appartientA(ecoleCourante())) {
      throw new RessourceIntrouvableException("Année académique", anneeId);
    }
    Niveau niveau = referentiel.niveauParId(niveauId);
    if (!niveau.appartientA(ecoleCourante())) {
      throw new RessourceIntrouvableException("Niveau", niveauId);
    }
    acces.verifier(DOSSIER_CONSULTER,
        Cible.niveau(null, niveau.getCycle().getId(), niveau.getId()));
    return inscriptions.rechercher(anneeId, niveauId, page).map(InscriptionVue::de);
  }

  /**
   * Le filtre d'isolation ne s'applique pas à un objet déjà présent dans la session : le service
   * vérifie aussi l'école des objets qu'il charge par identifiant (BNF12).
   */
  private static Long ecoleCourante() {
    return ContexteEcole.ecoleCourante().orElse(ContexteEcole.AUCUNE_ECOLE);
  }
}
