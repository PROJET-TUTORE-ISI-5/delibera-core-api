package com.delibera.referentiel.service;

import static com.delibera.referentiel.service.JournalReferentiel.CREATION;
import static com.delibera.referentiel.service.JournalReferentiel.MODIFICATION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.repository.ECRepository;
import com.delibera.referentiel.repository.UERepository;
import com.delibera.referentiel.service.VuesReferentiel.ElementCatalogueVue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link CatalogueService}. */
@Service
@Transactional(readOnly = true)
class CatalogueServiceImpl implements CatalogueService {

  static final String CODE_UE_DEJA_UTILISE = "CODE_UE_DEJA_UTILISE";
  static final String CODE_EC_DEJA_UTILISE = "CODE_EC_DEJA_UTILISE";

  private final UERepository ues;
  private final ECRepository ecs;
  private final JournalReferentiel journal;

  CatalogueServiceImpl(UERepository ues, ECRepository ecs, JournalReferentiel journal) {
    this.ues = ues;
    this.ecs = ecs;
    this.journal = journal;
  }

  @Override
  public Page<ElementCatalogueVue> listerUes(Pageable page) {
    return ues.findAll(page).map(CatalogueServiceImpl::vue);
  }

  @Override
  public ElementCatalogueVue lireUe(Long ueId) {
    return vue(Chargement.un(ues, ueId, "UE"));
  }

  @Override
  @Transactional
  public ElementCatalogueVue creerUe(String codeUE, String libelle) {
    if (ues.existsByCodeUE(codeUE)) {
      throw dejaUtilise(CODE_UE_DEJA_UTILISE, "d'UE", codeUE);
    }
    UE ue = ues.save(new UE(codeUE, libelle));
    ElementCatalogueVue vue = vue(ue);
    journal.ecrire("UE", CREATION, "UE", ue.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public ElementCatalogueVue modifierUe(Long ueId, String codeUE, String libelle) {
    UE ue = Chargement.un(ues, ueId, "UE");
    if (ues.existsByCodeUEAndIdNot(codeUE, ueId)) {
      throw dejaUtilise(CODE_UE_DEJA_UTILISE, "d'UE", codeUE);
    }
    ElementCatalogueVue avant = vue(ue);
    ue.modifier(codeUE, libelle);
    return journaliser("UE", "UE", ueId, avant, vue(ue));
  }

  @Override
  public Page<ElementCatalogueVue> listerEcs(Pageable page) {
    return ecs.findAll(page).map(CatalogueServiceImpl::vue);
  }

  @Override
  public ElementCatalogueVue lireEc(Long ecId) {
    return vue(Chargement.un(ecs, ecId, "EC"));
  }

  @Override
  @Transactional
  public ElementCatalogueVue creerEc(String codeEC, String libelle) {
    if (ecs.existsByCodeEC(codeEC)) {
      throw dejaUtilise(CODE_EC_DEJA_UTILISE, "d'EC", codeEC);
    }
    EC ec = ecs.save(new EC(codeEC, libelle));
    ElementCatalogueVue vue = vue(ec);
    journal.ecrire("EC", CREATION, "EC", ec.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public ElementCatalogueVue modifierEc(Long ecId, String codeEC, String libelle) {
    EC ec = Chargement.un(ecs, ecId, "EC");
    if (ecs.existsByCodeECAndIdNot(codeEC, ecId)) {
      throw dejaUtilise(CODE_EC_DEJA_UTILISE, "d'EC", codeEC);
    }
    ElementCatalogueVue avant = vue(ec);
    ec.modifier(codeEC, libelle);
    return journaliser("EC", "EC", ecId, avant, vue(ec));
  }

  private ElementCatalogueVue journaliser(String objet, String entite, Long id,
      ElementCatalogueVue avant, ElementCatalogueVue apres) {
    if (!apres.equals(avant)) {
      journal.ecrire(objet, MODIFICATION, entite, id, avant, apres);
    }
    return apres;
  }

  private static ElementCatalogueVue vue(UE ue) {
    return new ElementCatalogueVue(ue.getId(), ue.getCodeUE(), ue.getLibelle());
  }

  private static ElementCatalogueVue vue(EC ec) {
    return new ElementCatalogueVue(ec.getId(), ec.getCodeEC(), ec.getLibelle());
  }

  private static ConflitException dejaUtilise(String erreur, String genre, String code) {
    return new ConflitException(erreur,
        "Le code " + genre + " " + code + " est déjà utilisé dans l'école.");
  }
}
