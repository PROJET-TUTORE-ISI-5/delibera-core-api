package com.delibera.referentiel.service;

import static com.delibera.referentiel.service.JournalReferentiel.CREATION;
import static com.delibera.referentiel.service.JournalReferentiel.MODIFICATION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.repository.AnneeAcademiqueRepository;
import com.delibera.referentiel.repository.ClasseRepository;
import com.delibera.referentiel.repository.FiliereRepository;
import com.delibera.referentiel.repository.NiveauRepository;
import com.delibera.referentiel.repository.SpecialiteRepository;
import com.delibera.referentiel.service.VuesReferentiel.ClasseVue;
import com.delibera.referentiel.service.VuesReferentiel.DonneesClasse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ClasseService}. */
@Service
@Transactional(readOnly = true)
class ClasseServiceImpl implements ClasseService {

  static final String LIBELLE_CLASSE_DEJA_UTILISE = "LIBELLE_CLASSE_DEJA_UTILISE";

  private final ClasseRepository classes;
  private final AnneeAcademiqueRepository annees;
  private final NiveauRepository niveaux;
  private final FiliereRepository filieres;
  private final SpecialiteRepository specialites;
  private final JournalReferentiel journal;

  ClasseServiceImpl(ClasseRepository classes, AnneeAcademiqueRepository annees,
      NiveauRepository niveaux, FiliereRepository filieres, SpecialiteRepository specialites,
      JournalReferentiel journal) {
    this.classes = classes;
    this.annees = annees;
    this.niveaux = niveaux;
    this.filieres = filieres;
    this.specialites = specialites;
    this.journal = journal;
  }

  @Override
  public Page<ClasseVue> lister(Long anneeId, Long niveauId, Pageable page) {
    return classes.rechercher(anneeId, niveauId, page).map(ClasseVue::de);
  }

  @Override
  public ClasseVue lire(Long classeId) {
    return ClasseVue.de(Chargement.un(classes, classeId, "Classe"));
  }

  @Override
  @Transactional
  public ClasseVue creer(DonneesClasse d) {
    if (classes.existsByAnneeAcademiqueIdAndLibelle(d.anneeId(), d.libelle())) {
      throw libelleDejaUtilise(d.libelle());
    }
    Classe classe = classes.save(new Classe(Chargement.un(annees, d.anneeId(), "Année académique"),
        d.libelle(), Chargement.un(niveaux, d.niveauId(), "Niveau"),
        Chargement.un(filieres, d.filiereId(), "Filière"), specialite(d.specialiteId())));
    ClasseVue vue = ClasseVue.de(classe);
    journal.ecrire("CLASSE", CREATION, "Classe", classe.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public ClasseVue modifier(Long classeId, DonneesClasse d) {
    Classe classe = Chargement.un(classes, classeId, "Classe");
    Long anneeId = classe.getAnneeAcademique().getId();
    if (classes.existsByAnneeAcademiqueIdAndLibelleAndIdNot(anneeId, d.libelle(), classeId)) {
      throw libelleDejaUtilise(d.libelle());
    }
    ClasseVue avant = ClasseVue.de(classe);
    classe.modifier(d.libelle(), Chargement.un(niveaux, d.niveauId(), "Niveau"),
        Chargement.un(filieres, d.filiereId(), "Filière"), specialite(d.specialiteId()));
    ClasseVue apres = ClasseVue.de(classe);
    if (!apres.equals(avant)) {
      journal.ecrire("CLASSE", MODIFICATION, "Classe", classeId, avant, apres);
    }
    return apres;
  }

  private Specialite specialite(Long specialiteId) {
    return specialiteId == null ? null : Chargement.un(specialites, specialiteId, "Spécialité");
  }

  private static ConflitException libelleDejaUtilise(String libelle) {
    return new ConflitException(LIBELLE_CLASSE_DEJA_UTILISE,
        "L'année a déjà une classe « " + libelle + " ».");
  }
}
