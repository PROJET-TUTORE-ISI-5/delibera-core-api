package com.delibera.importation.service;

import static com.delibera.importation.service.ControleLigne.cle;

import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.AcquisECRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.service.ControleAccesService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Acquis des années antérieures et équivalences (type {@code ACQUIS}, lot 5 de M5).
 *
 * <p>Le fichier s'importe sur l'année ouverte ; chaque ligne crédite un EC du catalogue à un
 * étudiant inscrit cette année, au titre de l'année d'acquisition de la ligne : antérieure pour un
 * acquis historique, antérieure ou égale pour une équivalence (décisions 0012 et 0013). Un EC n'est crédité qu'une fois par étudiant (T10) : un acquis existant est
 * signalé, jamais modifié. Si la maquette de l'année d'acquisition programme l'EC, les crédits
 * doivent être les siens.
 */
@Component
class TraitementAcquis implements TraitementImport {

  private static final String MATRICULE = "matricule";
  private static final String CODE_EC = "code_ec";
  private static final String ANNEE = "annee";
  private static final String CREDITS = "credits";
  private static final String ORIGINE = "origine";
  private static final String DATE_ACQUISITION = "date_acquisition";

  /** Origines admises dans un fichier : {@code DELIBERATION} est réservée à la clôture (M7). */
  private static final Set<OrigineAcquis> ORIGINES_IMPORTABLES =
      Set.of(OrigineAcquis.IMPORT_HISTORIQUE, OrigineAcquis.EQUIVALENCE);

  private final ReferentielService referentiel;
  private final InscriptionAnnuelleRepository inscriptionsAnnuelles;
  private final AcquisECRepository acquis;
  private final ControleAccesService acces;

  TraitementAcquis(ReferentielService referentiel,
      InscriptionAnnuelleRepository inscriptionsAnnuelles, AcquisECRepository acquis,
      ControleAccesService acces) {
    this.referentiel = referentiel;
    this.inscriptionsAnnuelles = inscriptionsAnnuelles;
    this.acquis = acquis;
    this.acces = acces;
  }

  @Override
  public TypeDonneesImport type() {
    return TypeDonneesImport.ACQUIS;
  }

  @Override
  public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    PerimetreImport perimetre = new PerimetreImport(acces);
    Set<String> vus = new HashSet<>();
    List<AnomalieVue> anomalies = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      ControleLigne controle = new ControleLigne(ligne.numero(), anomalies);
      AcquisLu lu = lire(contexte, ligne, controle);
      if (lu == null) {
        continue;
      }
      perimetre.controler(lu.inscription().getNiveau(), MATRICULE, controle);
      String couple = lu.couple();
      if (!vus.add(couple)) {
        controle.anomalie(CODE_EC, CodesAnomalie.DOUBLON_FICHIER, "L'EC "
            + ligne.valeur(CODE_EC) + " est déjà crédité à l'étudiant " + ligne.valeur(MATRICULE)
            + " plus haut dans le fichier.");
      } else if (contexte.existants().contains(couple)) {
        controle.anomalie(CODE_EC, CodesAnomalie.ACQUIS_EXISTANT, "L'étudiant "
            + ligne.valeur(MATRICULE) + " a déjà acquis l'EC " + ligne.valeur(CODE_EC) + ".");
      }
    }
    return anomalies;
  }

  @Override
  public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    List<AcquisEC> nouveaux = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      AcquisLu lu = Objects.requireNonNull(lire(contexte, ligne,
          new ControleLigne(ligne.numero(), new ArrayList<>())), "ligne contrôlée");
      nouveaux.add(new AcquisEC(lu.inscription().getEtudiant(), lu.ec(), lu.annee(),
          lu.credits(), lu.origine(), lu.date(), importId));
    }
    acquis.saveAll(nouveaux);
    return nouveaux.size();
  }

  /**
   * Lit une ligne et la rattache ; signale chaque valeur fautive et rend {@code null} si la ligne
   * ne peut pas être enregistrée.
   */
  private AcquisLu lire(Contexte contexte, LigneImport ligne, ControleLigne controle) {
    String matricule = ligne.valeur(MATRICULE);
    InscriptionAnnuelle inscription = contexte.inscriptions().get(matricule);
    if (inscription == null && !matricule.isEmpty()) {
      controle.anomalie(MATRICULE, CodesAnomalie.ETUDIANT_NON_INSCRIT, "L'étudiant " + matricule
          + " n'a pas d'inscription annuelle pour l'année de l'import.");
    }
    EC ec = controle.reference(CODE_EC, ligne, contexte.ecs(), CodesAnomalie.EC_INCONNU,
        "EC inconnu du catalogue : ");
    AnneeAcademique annee = controle.reference(ANNEE, ligne, contexte.annees(),
        CodesAnomalie.ANNEE_INCONNUE, "Année académique inconnue : ");
    if (annee != null && annee.getDateDebut().isAfter(contexte.anneeImport().getDateDebut())) {
      controle.anomalie(ANNEE, CodesAnomalie.ANNEE_POSTERIEURE, "L'année " + annee.getCode()
          + " est postérieure à l'année de l'import " + contexte.anneeImport().getCode() + ".");
      annee = null;
    }
    // Case vide : signalée par le socle (VALEUR_OBLIGATOIRE).
    Integer credits = entier(ligne.valeur(CREDITS));
    if (credits == null && !ligne.valeur(CREDITS).isEmpty()) {
      controle.anomalie(CREDITS, CodesAnomalie.NOMBRE_INVALIDE, "Nombre entier attendu : "
          + ligne.valeur(CREDITS) + ".");
    } else if (credits != null && credits <= 0) {
      controle.anomalie(CREDITS, CodesAnomalie.CREDITS_INVALIDES,
          "Les crédits acquis doivent être positifs.");
      credits = null;
    } else if (credits != null && ec != null && annee != null) {
      credits = creditsCoherents(contexte, ec, annee, credits, controle);
    }
    OrigineAcquis origine = origine(ligne.valeur(ORIGINE));
    if (origine == null && !ligne.valeur(ORIGINE).isEmpty()) {
      controle.anomalie(ORIGINE, CodesAnomalie.ORIGINE_ACQUIS_INVALIDE, "Origine invalide : "
          + ligne.valeur(ORIGINE) + " (attendu : IMPORT_HISTORIQUE ou EQUIVALENCE).");
    }
    // Les acquis de l'année en cours viennent de sa délibération ; seule une équivalence peut y
    // être accordée (décision 0013).
    if (origine == OrigineAcquis.IMPORT_HISTORIQUE && annee != null
        && Objects.equals(annee.getId(), contexte.anneeImport().getId())) {
      controle.anomalie(ANNEE, CodesAnomalie.ANNEE_NON_ANTERIEURE, "Un acquis historique porte"
          + " sur une année antérieure à " + annee.getCode() + " ; l'année en cours n'admet que"
          + " des équivalences.");
      annee = null;
    }
    String valeurDate = ligne.valeur(DATE_ACQUISITION);
    LocalDate date = null;
    if (!valeurDate.isEmpty()) {
      date = ControleLigne.date(valeurDate).orElse(null);
      if (date == null) {
        controle.anomalie(DATE_ACQUISITION, CodesAnomalie.DATE_INVALIDE, "Date invalide : "
            + valeurDate + " (attendu : AAAA-MM-JJ ou JJ/MM/AAAA).");
        return null;
      }
    }
    if (inscription == null || ec == null || annee == null || credits == null
        || origine == null) {
      return null;
    }
    // Sans date, l'acquis date de la fin de son année (décision 0013).
    return new AcquisLu(inscription, ec, annee, credits, origine,
        date != null ? date : annee.getDateFin());
  }

  /**
   * Crédits de l'EC dans la maquette de l'année d'acquisition, quand elle le programme ; une
   * année antérieure sans maquette dans Delibera ne permet pas de contrôle.
   */
  private Integer creditsCoherents(Contexte contexte, EC ec, AnneeAcademique annee, int credits,
      ControleLigne controle) {
    Set<Integer> prevus = contexte.creditsParAnnee()
        .computeIfAbsent(annee.getId(), id -> creditsDeLaMaquette(id))
        .getOrDefault(ec.getId(), Set.of());
    if (!prevus.isEmpty() && !prevus.contains(credits)) {
      controle.anomalie(CREDITS, CodesAnomalie.CREDITS_INCOHERENTS, "L'EC " + ec.getCodeEC()
          + " vaut " + prevus.stream().sorted().map(String::valueOf)
              .collect(Collectors.joining(" ou ")) + " crédits dans la maquette "
          + annee.getCode() + ".");
      return null;
    }
    return credits;
  }

  private Map<Long, Set<Integer>> creditsDeLaMaquette(Long anneeId) {
    Map<Long, Set<Integer>> parEc = new HashMap<>();
    for (MaquetteUE maquette : referentiel.maquettes(anneeId)) {
      for (Enseignement enseignement : maquette.getEnseignements()) {
        parEc.computeIfAbsent(enseignement.getEc().getId(), id -> new HashSet<>())
            .add(enseignement.getCredits());
      }
    }
    return parEc;
  }

  private static Integer entier(String valeur) {
    try {
      return valeur.isEmpty() ? null : Integer.valueOf(valeur.strip());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static OrigineAcquis origine(String valeur) {
    try {
      OrigineAcquis origine = OrigineAcquis.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
      return ORIGINES_IMPORTABLES.contains(origine) ? origine : null;
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  // --- Rattachement ---

  private Contexte contexte(Long anneeId, List<LigneImport> lignes) {
    Set<String> matricules = lignes.stream().map(l -> l.valeur(MATRICULE))
        .filter(m -> !m.isEmpty()).collect(Collectors.toSet());
    Map<String, InscriptionAnnuelle> parMatricule = matricules.isEmpty() ? Map.of()
        : inscriptionsAnnuelles.deMatricules(anneeId, matricules).stream()
            .collect(Collectors.toMap(i -> i.getEtudiant().getMatricule(),
                Function.identity()));
    Set<String> existants = parMatricule.isEmpty() ? Set.of()
        : Set.copyOf(acquis.couples(parMatricule.values().stream()
            .map(i -> i.getEtudiant().getId()).toList()));
    List<AnneeAcademique> annees = referentiel.annees();
    AnneeAcademique anneeImport = annees.stream()
        .filter(a -> Objects.equals(a.getId(), anneeId)).findFirst().orElseThrow();
    return new Contexte(anneeImport, parMatricule,
        ControleLigne.parCle(referentiel.ecs(), EC::getCodeEC),
        ControleLigne.parCle(annees, AnneeAcademique::getCode), existants, new HashMap<>());
  }

  /**
   * Année de l'import, inscriptions annuelles par matricule, catalogue des EC et années par code,
   * couples « étudiant|EC » déjà crédités, crédits des EC par année (lus au besoin).
   */
  private record Contexte(AnneeAcademique anneeImport,
      Map<String, InscriptionAnnuelle> inscriptions, Map<String, EC> ecs,
      Map<String, AnneeAcademique> annees, Set<String> existants,
      Map<Long, Map<Long, Set<Integer>>> creditsParAnnee) {}

  /** Ligne lue et rattachée. */
  private record AcquisLu(InscriptionAnnuelle inscription, EC ec, AnneeAcademique annee,
      int credits, OrigineAcquis origine, LocalDate date) {

    /** Même étudiant, même EC. */
    String couple() {
      return inscription.getEtudiant().getId() + "|" + ec.getId();
    }
  }
}
