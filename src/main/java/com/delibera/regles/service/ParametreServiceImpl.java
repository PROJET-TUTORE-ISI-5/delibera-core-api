package com.delibera.regles.service;

import static com.delibera.regles.service.JournalRegles.PARAMETRES_ACTIVES;
import static com.delibera.regles.service.JournalRegles.PARAMETRES_ARCHIVES;
import static com.delibera.regles.service.JournalRegles.PARAMETRES_CREES;
import static com.delibera.regles.service.JournalRegles.PARAMETRES_MODIFIES;
import static com.delibera.regles.service.JournalRegles.PARAMETRES_NOUVELLE_VERSION;

import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.StatutVersion;
import com.delibera.regles.repository.ParametreDeliberationRepository;
import com.delibera.regles.service.VuesRegles.DonneesParametres;
import com.delibera.regles.service.VuesRegles.DonneesReglages;
import com.delibera.regles.service.VuesRegles.JeuParametresVue;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implémentation de {@link ParametreService}. */
@Service
@Transactional(readOnly = true)
class ParametreServiceImpl implements ParametreService {

  static final String PORTEE_DEJA_COUVERTE = "PORTEE_DEJA_COUVERTE";
  static final String BROUILLON_EXISTANT = "BROUILLON_EXISTANT";

  private final ParametreDeliberationRepository jeux;
  private final ReferentielService referentiel;
  private final ResolutionService resolution;
  private final JournalRegles journal;
  private final Clock horloge;

  @Autowired
  ParametreServiceImpl(ParametreDeliberationRepository jeux, ReferentielService referentiel,
      ResolutionService resolution, JournalRegles journal) {
    this(jeux, referentiel, resolution, journal, Clock.systemUTC());
  }

  ParametreServiceImpl(ParametreDeliberationRepository jeux, ReferentielService referentiel,
      ResolutionService resolution, JournalRegles journal, Clock horloge) {
    this.jeux = jeux;
    this.referentiel = referentiel;
    this.resolution = resolution;
    this.journal = journal;
    this.horloge = horloge;
  }

  @Override
  public Page<JeuParametresVue> lister(Pageable page) {
    Contexte contexte = contexte();
    return jeux.findAll(page).map(contexte::vue);
  }

  @Override
  public JeuParametresVue lire(Long jeuId) {
    return contexte().vue(charger(jeuId));
  }

  @Override
  @Transactional
  public JeuParametresVue creer(DonneesParametres donnees) {
    ParametreDeliberation jeu = new ParametreDeliberation(
        referentiel.anneeParId(donnees.anneeId()), donnees.portee(),
        donnees.cycleId() == null ? null : referentiel.cycleParId(donnees.cycleId()),
        donnees.niveauId() == null ? null : referentiel.niveauParId(donnees.niveauId()),
        donnees.reglages());
    if (versions(jeu).findAny().isPresent()) {
      throw new ConflitException(PORTEE_DEJA_COUVERTE, "Un jeu existe déjà pour cette portée "
          + "et cette année : ouvrez-le pour le modifier ou en créer une version.");
    }
    jeu = jeux.save(jeu);
    JeuParametresVue vue = contexte().vue(jeu);
    journal.parametres(PARAMETRES_CREES, jeu.getId(), null, vue);
    return vue;
  }

  @Override
  @Transactional
  public JeuParametresVue modifier(Long jeuId, DonneesParametres donnees) {
    ParametreDeliberation jeu = charger(jeuId);
    Contexte contexte = contexte();
    JeuParametresVue avant = contexte.vue(jeu);
    jeu.modifier(donnees.reglages(), jeux.deliberationsFigees(jeuId) > 0);
    JeuParametresVue apres = contexte.vue(jeu);
    if (!apres.equals(avant)) {
      journal.parametres(PARAMETRES_MODIFIES, jeuId, avant, apres);
    }
    return apres;
  }

  @Override
  @Transactional
  public JeuParametresVue nouvelleVersion(Long jeuId, DonneesReglages donnees) {
    ParametreDeliberation source = charger(jeuId);
    List<ParametreDeliberation> versions = versions(source).toList();
    if (versions.stream().anyMatch(j -> j.getStatut() == StatutVersion.BROUILLON)) {
      throw new ConflitException(BROUILLON_EXISTANT,
          "Ce jeu a déjà un brouillon : reprenez-le.");
    }
    int numero = versions.stream().mapToInt(ParametreDeliberation::getVersion).max()
        .orElse(source.getVersion()) + 1;
    ParametreDeliberation version = jeux.save(source.nouvelleVersion(numero, donnees.reglages()));
    Contexte contexte = contexte();
    JeuParametresVue vue = contexte.vue(version);
    journal.parametres(PARAMETRES_NOUVELLE_VERSION, version.getId(), contexte.vue(source), vue);
    return vue;
  }

  @Override
  @Transactional
  public JeuParametresVue activer(Long jeuId) {
    ParametreDeliberation jeu = charger(jeuId);
    jeu.verifierActivable();
    JeuParametresVue avant = contexte().vue(jeu);
    // L'index unique n'admet qu'un jeu actif par portée et par année : archiver d'abord.
    for (ParametreDeliberation actif : versions(jeu)
        .filter(j -> j.getStatut() == StatutVersion.ACTIVE).toList()) {
      JeuParametresVue avantArchive = contexte().vue(actif);
      actif.archiver();
      journal.parametres(PARAMETRES_ARCHIVES, actif.getId(), avantArchive, contexte().vue(actif));
    }
    jeux.flush();
    jeu.activer(LocalDateTime.now(horloge));
    JeuParametresVue apres = contexte().vue(jeu);
    journal.parametres(PARAMETRES_ACTIVES, jeuId, avant, apres);
    return apres;
  }

  @Override
  public JeuParametresVue applicable(Long anneeId, Long niveauId) {
    return contexte().vue(resolution.parametresApplicables(anneeId, niveauId));
  }

  /** Versions de même année et de même portée que le jeu (lui compris, s'il est enregistré). */
  private Stream<ParametreDeliberation> versions(ParametreDeliberation jeu) {
    return jeux.findByAnneeId(jeu.getAnnee().getId()).stream().filter(j -> j.memePortee(jeu));
  }

  private ParametreDeliberation charger(Long jeuId) {
    return jeux.findById(jeuId).orElseThrow(
        () -> new RessourceIntrouvableException("Jeu de paramètres de délibération", jeuId));
  }

  private Contexte contexte() {
    return new Contexte(jeux.findByStatut(StatutVersion.ACTIVE), referentiel.niveaux(),
        jeux::deliberationsFigees);
  }

  /**
   * Jeux actifs et niveaux de l'école, lus une fois par requête, pour calculer les niveaux que
   * chaque jeu actif couvre réellement (A2).
   */
  private record Contexte(List<ParametreDeliberation> actifs, List<Niveau> niveaux,
      ToIntFunction<Long> figees) {

    JeuParametresVue vue(ParametreDeliberation jeu) {
      List<Niveau> appliques = jeu.getStatut() != StatutVersion.ACTIVE ? List.of()
          : niveaux.stream().filter(n -> ParametreDeliberation.plusPrecis(actifs.stream()
                  .filter(a -> a.getAnnee().getId().equals(jeu.getAnnee().getId())).toList(), n)
              .filter(j -> j.getId().equals(jeu.getId())).isPresent())
          .toList();
      // Délibérations en séance ou au-delà : un jeu qu'elles ont figé ne se modifie plus sur
      // place (décision 0041)
      int deliberations = jeu.getId() == null ? 0 : figees.applyAsInt(jeu.getId());
      return JeuParametresVue.de(jeu, appliques, deliberations, deliberations > 0);
    }
  }
}
