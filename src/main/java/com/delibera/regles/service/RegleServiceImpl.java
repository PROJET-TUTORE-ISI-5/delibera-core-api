package com.delibera.regles.service;

import static com.delibera.regles.service.JournalRegles.REGLE_ACTIVEE;
import static com.delibera.regles.service.JournalRegles.REGLE_ARCHIVEE;
import static com.delibera.regles.service.JournalRegles.REGLE_CREEE;
import static com.delibera.regles.service.JournalRegles.REGLE_MODIFIEE;
import static com.delibera.regles.service.JournalRegles.REGLE_NOUVELLE_VERSION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.ConditionRegle;
import com.delibera.regles.domaine.ReglePassage;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.repository.ReglePassageRepository;
import com.delibera.regles.service.VuesRegles.DonneesCondition;
import com.delibera.regles.service.VuesRegles.DonneesRegle;
import com.delibera.regles.service.VuesRegles.DonneesVersionRegle;
import com.delibera.regles.service.VuesRegles.ReglePassageVue;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link RegleService}. */
@Service
@Transactional(readOnly = true)
class RegleServiceImpl implements RegleService {

  static final String CODE_REGLE_DEJA_UTILISE = "CODE_REGLE_DEJA_UTILISE";
  static final String BROUILLON_EXISTANT = "BROUILLON_EXISTANT";

  /**
   * Délibérations qui ont figé une version. M7 n'existe pas encore : aucune délibération ne fige
   * de règle, et une version active ne se modifie de toute façon pas (T09).
   */
  private static final int DELIBERATIONS = 0;

  private final ReglePassageRepository regles;
  private final ReferentielService referentiel;
  private final ControleAccesService acces;
  private final JournalRegles journal;
  private final Clock horloge;

  @Autowired
  RegleServiceImpl(ReglePassageRepository regles, ReferentielService referentiel,
      ControleAccesService acces, JournalRegles journal) {
    this(regles, referentiel, acces, journal, Clock.systemUTC());
  }

  RegleServiceImpl(ReglePassageRepository regles, ReferentielService referentiel,
      ControleAccesService acces, JournalRegles journal, Clock horloge) {
    this.regles = regles;
    this.referentiel = referentiel;
    this.acces = acces;
    this.journal = journal;
    this.horloge = horloge;
  }

  @Override
  public Page<ReglePassageVue> lister(Pageable page) {
    return regles.findAll(page).map(RegleServiceImpl::vue);
  }

  @Override
  public ReglePassageVue lire(Long regleId) {
    return vue(charger(regleId));
  }

  @Override
  public List<ReglePassageVue> versions(String code) {
    List<ReglePassage> versions = regles.findByCodeOrderByVersionDesc(normaliser(code));
    if (versions.isEmpty()) {
      throw new RessourceIntrouvableException("Règle de passage", code);
    }
    return versions.stream().map(RegleServiceImpl::vue).toList();
  }

  @Override
  @Transactional
  public ReglePassageVue creer(DonneesRegle donnees) {
    String code = normaliser(donnees.code());
    if (regles.existsByCode(code)) {
      throw codeDejaUtilise(code);
    }
    Niveau niveau = niveauAutorise(donnees.niveauId());
    ReglePassage regle = regles.save(new ReglePassage(code, donnees.libelle(), niveau,
        filiere(donnees.filiereId()), specialite(donnees.specialiteId()), donnees.dateEffet(),
        donnees.combinaison(), conditions(donnees.conditions())));
    ReglePassageVue vue = vue(regle);
    journal.regle(REGLE_CREEE, regle.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public ReglePassageVue modifier(Long regleId, DonneesRegle donnees) {
    ReglePassage regle = charger(regleId);
    autoriser(regle.getNiveau());
    ReglePassageVue avant = vue(regle);
    if (regle.estModifiable() && regle.getVersion() == 1) {
      String code = normaliser(donnees.code());
      if (regles.existsByCodeAndIdNot(code, regleId)) {
        throw codeDejaUtilise(code);
      }
      regle.definirPortee(code, niveauAutorise(donnees.niveauId()),
          filiere(donnees.filiereId()), specialite(donnees.specialiteId()));
    }
    regle.reviser(donnees.libelle(), donnees.dateEffet(), donnees.combinaison(),
        conditions(donnees.conditions()));
    ReglePassageVue apres = vue(regle);
    if (!apres.equals(avant)) {
      journal.regle(REGLE_MODIFIEE, regleId, avant, apres);
    }
    return apres;
  }

  @Override
  @Transactional
  public ReglePassageVue nouvelleVersion(Long regleId, DonneesVersionRegle donnees) {
    ReglePassage source = charger(regleId);
    autoriser(source.getNiveau());
    if (regles.existsByCodeAndStatut(source.getCode(), StatutVersion.BROUILLON)) {
      throw new ConflitException(BROUILLON_EXISTANT, "La règle " + source.getCode()
          + " a déjà un brouillon : reprenez-le.");
    }
    ReglePassage version = source.nouvelleVersion(regles.versionMax(source.getCode()) + 1);
    version.reviser(donnees.libelle(), donnees.dateEffet(), donnees.combinaison(),
        conditions(donnees.conditions()));
    version = regles.save(version);
    ReglePassageVue vue = vue(version);
    journal.regle(REGLE_NOUVELLE_VERSION, version.getId(), vue(source), vue);
    return vue;
  }

  @Override
  @Transactional
  public ReglePassageVue activer(Long regleId) {
    ReglePassage regle = charger(regleId);
    autoriser(regle.getNiveau());
    regle.verifierActivable();
    ReglePassageVue avant = vue(regle);
    // L'index unique n'admet qu'une version active par portée : archiver d'abord.
    for (ReglePassage active : regles.findByNiveauIdAndStatut(regle.getNiveau().getId(),
        StatutVersion.ACTIVE)) {
      if (active.memePortee(regle)) {
        ReglePassageVue avantArchive = vue(active);
        active.archiver();
        journal.regle(REGLE_ARCHIVEE, active.getId(), avantArchive, vue(active));
      }
    }
    regles.flush();
    regle.activer(LocalDateTime.now(horloge));
    ReglePassageVue apres = vue(regle);
    journal.regle(REGLE_ACTIVEE, regleId, avant, apres);
    return apres;
  }

  /** Conditions dans l'ordre voulu, renumérotées 1, 2, 3… */
  private List<ConditionRegle> conditions(List<DonneesCondition> donnees) {
    List<DonneesCondition> triees = new ArrayList<>(donnees);
    triees.sort(Comparator.comparing(DonneesCondition::ordre));
    List<ConditionRegle> conditions = new ArrayList<>();
    for (int i = 0; i < triees.size(); i++) {
      DonneesCondition c = triees.get(i);
      conditions.add(new ConditionRegle(i + 1, c.variable(), c.operateur(), c.valeur(),
          c.derogeable(), c.seuilLimite(),
          c.niveauId() == null ? null : referentiel.niveauParId(c.niveauId()),
          c.ueId() == null ? null : referentiel.ueParId(c.ueId())));
    }
    return conditions;
  }

  /** Niveau de départ, sur lequel l'utilisateur doit détenir REGLE_GERER (A8). */
  private Niveau niveauAutorise(Long niveauId) {
    Niveau niveau = referentiel.niveauParId(niveauId);
    autoriser(niveau);
    return niveau;
  }

  private void autoriser(Niveau niveau) {
    acces.verifier("REGLE_GERER", Cible.niveau(null, niveau.getCycle().getId(), niveau.getId()));
  }

  private Filiere filiere(Long filiereId) {
    return filiereId == null ? null : referentiel.filiereParId(filiereId);
  }

  private Specialite specialite(Long specialiteId) {
    return specialiteId == null ? null : referentiel.specialiteParId(specialiteId);
  }

  private ReglePassage charger(Long regleId) {
    return regles.findById(regleId)
        .orElseThrow(() -> new RessourceIntrouvableException("Règle de passage", regleId));
  }

  private static ReglePassageVue vue(ReglePassage regle) {
    return ReglePassageVue.de(regle, DELIBERATIONS);
  }

  private static String normaliser(String code) {
    return code.trim().toUpperCase(Locale.ROOT);
  }

  private static ConflitException codeDejaUtilise(String code) {
    return new ConflitException(CODE_REGLE_DEJA_UTILISE,
        "Le code de règle " + code + " est déjà utilisé dans l'école.");
  }
}
