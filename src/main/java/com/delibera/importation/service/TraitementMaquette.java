package com.delibera.importation.service;

import static com.delibera.importation.service.ControleLigne.cle;
import static com.delibera.importation.service.ControleLigne.parCle;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionEnseignement;
import com.delibera.referentiel.domaine.MaquetteUE.DefinitionTypeEvaluation;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Semestre;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.domaine.UE;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.service.ControleAccesService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Maquette de l'année (type {@code MAQUETTE}, lot 3 de M5).
 *
 * <p>Une ligne décrit un type d'évaluation d'un EC d'une UE, programmée à un niveau et à un
 * semestre pour une filière (et éventuellement une spécialité). Les lignes d'une même UE, d'un
 * même niveau et d'un même semestre forment une UE programmée ({@link MaquetteUE}) : filières et
 * spécialités réunies, un enseignement par EC, ses types d'évaluation. Une UE programmée est
 * enregistrée entière ou pas du tout : si l'une de ses lignes est en anomalie, les autres sont
 * signalées {@code UE_INCOMPLETE} ; une ligne exclue à la validation retire son évaluation de
 * l'UE, contrôlée de nouveau sans elle. UE et EC inconnus sont ajoutés au catalogue ; une
 * UE déjà programmée n'est jamais modifiée par un import.
 */
@Component
class TraitementMaquette implements TraitementImport {

  private static final String SEMESTRE = "semestre";
  private static final String NIVEAU = "niveau";
  private static final String FILIERE = "filiere";
  private static final String SPECIALITE = "specialite";
  private static final String CODE_UE = "code_ue";
  private static final String LIBELLE_UE = "libelle_ue";
  private static final String CODE_EC = "code_ec";
  private static final String LIBELLE_EC = "libelle_ec";
  private static final String CREDITS = "credits";
  private static final String TYPE_EVALUATION = "type_evaluation";
  private static final String POURCENTAGE = "pourcentage";
  private static final String LIBELLE_EVALUATION = "libelle_evaluation";
  private static final String OBLIGATOIRE = "obligatoire";

  private static final int LONGUEUR_CODE = 20;
  private static final int LONGUEUR_LIBELLE = 150;
  private static final int LONGUEUR_LIBELLE_EVALUATION = 100;

  private final ReferentielService referentiel;
  private final ControleAccesService acces;

  TraitementMaquette(ReferentielService referentiel, ControleAccesService acces) {
    this.referentiel = referentiel;
    this.acces = acces;
  }

  @Override
  public TypeDonneesImport type() {
    return TypeDonneesImport.MAQUETTE;
  }

  @Override
  public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId);
    PerimetreImport perimetre = new PerimetreImport(acces);
    List<AnomalieVue> anomalies = new ArrayList<>();
    Map<Integer, LigneMaquette> lues = new HashMap<>();
    for (LigneImport ligne : lignes) {
      ControleLigne controle = new ControleLigne(ligne.numero(), anomalies);
      int avant = anomalies.size();
      LigneMaquette lue = lire(contexte, ligne, controle);
      if (lue != null) {
        perimetre.controler(lue.niveau(), NIVEAU, controle);
      }
      if (lue != null && anomalies.size() == avant) {
        lues.put(ligne.numero(), lue);
      }
    }
    for (List<LigneImport> groupe : groupes(contexte, lignes).values()) {
      List<LigneImport> fautives = groupe.stream().filter(l -> !lues.containsKey(l.numero()))
          .toList();
      if (!fautives.isEmpty()) {
        groupe.stream().filter(l -> lues.containsKey(l.numero())).forEach(l ->
            new ControleLigne(l.numero(), anomalies).anomalie(CODE_UE, CodesAnomalie.UE_INCOMPLETE,
                "Une autre ligne de l'UE " + l.valeur(CODE_UE) + " (ligne "
                    + fautives.getFirst().numero() + ") est en anomalie : l'UE n'est pas "
                    + "enregistrée."));
        continue;
      }
      List<LigneMaquette> lignesGroupe = groupe.stream().map(l -> lues.get(l.numero())).toList();
      Optional<String[]> erreur = verifier(contexte, lignesGroupe);
      erreur.ifPresent(e -> groupe.forEach(l ->
          new ControleLigne(l.numero(), anomalies).anomalie(e[0], e[1], e[2])));
    }
    anomalies.sort((a, b) -> Integer.compare(a.ligne(), b.ligne()));
    return anomalies;
  }

  @Override
  public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId);
    Map<String, UE> ues = new HashMap<>(contexte.ues());
    Map<String, EC> ecs = new HashMap<>(contexte.ecs());
    for (List<LigneImport> groupe : groupes(contexte, lignes).values()) {
      List<LigneMaquette> lues = groupe.stream()
          .map(l -> lire(contexte, l, new ControleLigne(l.numero(), new ArrayList<>())))
          .toList();
      MaquetteUE maquette = construire(lues,
          l -> ues.computeIfAbsent(cle(l.codeUe()),
              c -> referentiel.ajouter(new UE(l.codeUe(), l.libelleUe()))),
          l -> ecs.computeIfAbsent(cle(l.codeEc()),
              c -> referentiel.ajouter(new EC(l.codeEc(), l.libelleEc()))));
      referentiel.programmer(maquette);
    }
    return lignes.size();
  }

  // --- Lecture d'une ligne ---

  /** Valeurs lues et rattachées ; nul si la ligne est en anomalie. */
  private static LigneMaquette lire(Contexte contexte, LigneImport ligne,
      ControleLigne controle) {
    int avant = controle.anomalies().size();
    controle.longueur(CODE_UE, ligne.valeur(CODE_UE), LONGUEUR_CODE);
    controle.longueur(CODE_EC, ligne.valeur(CODE_EC), LONGUEUR_CODE);
    controle.longueur(LIBELLE_UE, ligne.valeur(LIBELLE_UE), LONGUEUR_LIBELLE);
    controle.longueur(LIBELLE_EC, ligne.valeur(LIBELLE_EC), LONGUEUR_LIBELLE);
    String libelleEvaluation = ligne.valeur(LIBELLE_EVALUATION).isEmpty()
        ? ligne.valeur(TYPE_EVALUATION).strip().toUpperCase(Locale.ROOT)
        : ligne.valeur(LIBELLE_EVALUATION);
    controle.longueur(LIBELLE_EVALUATION, libelleEvaluation, LONGUEUR_LIBELLE_EVALUATION);
    Semestre semestre = controle.reference(SEMESTRE, ligne, contexte.semestres(),
        CodesAnomalie.SEMESTRE_INCONNU, "Semestre inconnu pour cette année : ");
    Niveau niveau = controle.reference(NIVEAU, ligne, contexte.niveaux(),
        CodesAnomalie.NIVEAU_INCONNU, "Niveau inconnu dans l'école : ");
    Filiere filiere = controle.reference(FILIERE, ligne, contexte.filieres(),
        CodesAnomalie.FILIERE_INCONNUE, "Filière inconnue dans l'école : ");
    Specialite specialite = controle.reference(SPECIALITE, ligne, contexte.specialites(),
        CodesAnomalie.SPECIALITE_INCONNUE, "Spécialité inconnue dans l'école : ");
    Integer credits = entier(ligne.valeur(CREDITS));
    if (credits == null && !ligne.valeur(CREDITS).isEmpty()) {
      controle.anomalie(CREDITS, CodesAnomalie.NOMBRE_INVALIDE, "Nombre de crédits illisible : "
          + ligne.valeur(CREDITS) + ".");
    }
    BigDecimal pourcentage = decimal(ligne.valeur(POURCENTAGE));
    if (pourcentage == null && !ligne.valeur(POURCENTAGE).isEmpty()) {
      controle.anomalie(POURCENTAGE, CodesAnomalie.NOMBRE_INVALIDE, "Pourcentage illisible : "
          + ligne.valeur(POURCENTAGE) + ".");
    }
    NatureEvaluation nature = nature(ligne.valeur(TYPE_EVALUATION));
    if (nature == null && !ligne.valeur(TYPE_EVALUATION).isEmpty()) {
      controle.anomalie(TYPE_EVALUATION, CodesAnomalie.TYPE_EVALUATION_INCONNU,
          "Type d'évaluation inconnu : " + ligne.valeur(TYPE_EVALUATION)
              + " (attendu : CC, TP, SN ou RAT).");
    }
    Boolean obligatoire = ouiNon(ligne.valeur(OBLIGATOIRE));
    if (obligatoire == null) {
      controle.anomalie(OBLIGATOIRE, CodesAnomalie.OUI_NON_INVALIDE, "Valeur illisible : "
          + ligne.valeur(OBLIGATOIRE) + " (attendu : OUI ou NON).");
    }
    boolean complete = obligatoire != null && semestre != null && niveau != null && filiere != null && credits != null
        && pourcentage != null && nature != null
        && (specialite != null || ligne.valeur(SPECIALITE).isEmpty());
    if (!complete || controle.anomalies().size() > avant) {
      return null;
    }
    return new LigneMaquette(ligne.numero(), semestre, niveau, filiere, specialite,
        ligne.valeur(CODE_UE), ligne.valeur(LIBELLE_UE), ligne.valeur(CODE_EC),
        ligne.valeur(LIBELLE_EC), credits, nature, libelleEvaluation, pourcentage,
        obligatoire);
  }

  /** OUI ou NON (O/N, VRAI/FAUX, 1/0 acceptés) ; OUI si vide ; nul si illisible. */
  static Boolean ouiNon(String valeur) {
    return switch (valeur.strip().toUpperCase(Locale.ROOT)) {
      case "", "OUI", "O", "VRAI", "TRUE", "1" -> Boolean.TRUE;
      case "NON", "N", "FAUX", "FALSE", "0" -> Boolean.FALSE;
      default -> null;
    };
  }

  private static Integer entier(String valeur) {
    try {
      return valeur.isEmpty() ? null : Integer.valueOf(valeur.strip());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /** Nombre décimal, avec un point ou une virgule. */
  static BigDecimal decimal(String valeur) {
    try {
      return valeur.isEmpty() ? null : new BigDecimal(valeur.strip().replace(',', '.'));
    } catch (NumberFormatException e) {
      return null;
    }
  }

  private static NatureEvaluation nature(String valeur) {
    try {
      return valeur.isEmpty() ? null
          : NatureEvaluation.valueOf(valeur.strip().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  // --- UE programmées ---

  /**
   * Lignes de chaque UE programmée : même UE, même niveau, même semestre (« S2 » et « 2 »
   * désignent le même semestre).
   */
  private static Map<String, List<LigneImport>> groupes(Contexte contexte,
      List<LigneImport> lignes) {
    return lignes.stream().collect(Collectors.groupingBy(l -> {
      Semestre semestre = ControleLigne.trouver(contexte.semestres(), l.valeur(SEMESTRE));
      String cleSemestre = semestre == null ? cle(l.valeur(SEMESTRE)) : "#" + semestre.getId();
      return cle(l.valeur(CODE_UE)) + "|" + cle(l.valeur(NIVEAU)) + "|" + cleSemestre;
    }, LinkedHashMap::new, Collectors.toList()));
  }

  /**
   * Contrôles d'une UE programmée complète : pas déjà programmée, crédits et évaluations
   * cohérents d'une ligne à l'autre, règles de M3 ({@link MaquetteUE}).
   *
   * @return colonne, code et message de la première erreur, vide si l'UE est enregistrable
   */
  private static Optional<String[]> verifier(Contexte contexte, List<LigneMaquette> lignes) {
    LigneMaquette premiere = lignes.getFirst();
    if (contexte.programmees().contains(cleProgrammee(cle(premiere.codeUe()),
        premiere.niveau(), premiere.semestre()))) {
      return Optional.of(new String[] {CODE_UE, CodesAnomalie.MAQUETTE_EXISTANTE, "L'UE "
          + premiere.codeUe() + " est déjà programmée en " + premiere.niveau().getCode()
          + " au semestre " + premiere.semestre().getLibelle() + "."});
    }
    Map<String, UE> ues = new HashMap<>(contexte.ues());
    Map<String, EC> ecs = new HashMap<>(contexte.ecs());
    try {
      construire(lignes,
          l -> ues.computeIfAbsent(cle(l.codeUe()), c -> new UE(l.codeUe(), l.libelleUe())),
          l -> ecs.computeIfAbsent(cle(l.codeEc()), c -> new EC(l.codeEc(), l.libelleEc())));
      return Optional.empty();
    } catch (Incoherence e) {
      return Optional.of(new String[] {e.colonne, e.code, e.getMessage()});
    } catch (RegleMetierException e) {
      return Optional.of(new String[] {colonneDe(e.getCode()), e.getCode(), e.getMessage()});
    }
  }

  /**
   * UE programmée décrite par ses lignes.
   *
   * @throws Incoherence crédits ou évaluation différents d'une ligne à l'autre
   * @throws RegleMetierException règles de {@link MaquetteUE} et de l'enseignement
   */
  private static MaquetteUE construire(List<LigneMaquette> lignes,
      Function<LigneMaquette, UE> ue, Function<LigneMaquette, EC> ec) {
    Set<Filiere> filieres = new LinkedHashSet<>();
    Set<Specialite> specialites = new LinkedHashSet<>();
    Map<String, Integer> credits = new LinkedHashMap<>();
    Map<String, EC> parEc = new LinkedHashMap<>();
    Map<String, Map<String, DefinitionTypeEvaluation>> types = new LinkedHashMap<>();
    LigneMaquette premiere = lignes.getFirst();
    for (LigneMaquette ligne : lignes) {
      if (ligne.obligatoire() != premiere.obligatoire()) {
        throw new Incoherence(OBLIGATOIRE, CodesAnomalie.OBLIGATOIRE_INCOHERENT, "L'UE "
            + ligne.codeUe() + " est dite obligatoire et optionnelle selon les lignes.");
      }
      filieres.add(ligne.filiere());
      if (ligne.specialite() != null) {
        specialites.add(ligne.specialite());
      }
      String codeEc = cle(ligne.codeEc());
      parEc.computeIfAbsent(codeEc, c -> ec.apply(ligne));
      Integer dejaLus = credits.putIfAbsent(codeEc, ligne.credits());
      if (dejaLus != null && dejaLus != ligne.credits()) {
        throw new Incoherence(CREDITS, CodesAnomalie.CREDITS_INCOHERENTS, "L'EC "
            + ligne.codeEc() + " a des crédits différents d'une ligne à l'autre.");
      }
      DefinitionTypeEvaluation type = new DefinitionTypeEvaluation(ligne.nature(),
          ligne.libelleEvaluation(), ligne.pourcentage());
      DefinitionTypeEvaluation deja = types.computeIfAbsent(codeEc, c -> new LinkedHashMap<>())
          .putIfAbsent(cle(ligne.libelleEvaluation()), type);
      if (deja != null && (deja.nature() != type.nature()
          || deja.pourcentage().compareTo(type.pourcentage()) != 0)) {
        throw new Incoherence(POURCENTAGE, CodesAnomalie.EVALUATION_INCOHERENTE, "L'évaluation « "
            + ligne.libelleEvaluation() + " » de l'EC " + ligne.codeEc()
            + " a un type ou un pourcentage différent d'une ligne à l'autre.");
      }
    }
    List<DefinitionEnseignement> enseignements = parEc.entrySet().stream()
        .map(e -> new DefinitionEnseignement(e.getValue(), credits.get(e.getKey()),
            List.copyOf(types.get(e.getKey()).values())))
        .toList();
    return new MaquetteUE(ue.apply(premiere), premiere.niveau(), premiere.semestre(),
        premiere.obligatoire(), filieres, specialites, enseignements);
  }

  private static String colonneDe(String code) {
    return switch (code) {
      case "FILIERE_NE_COUVRE_PAS_NIVEAU" -> FILIERE;
      case "SPECIALITE_HORS_FILIERE" -> SPECIALITE;
      case "CREDITS_INVALIDES" -> CREDITS;
      case "POURCENTAGE_INVALIDE", "POURCENTAGES_INVALIDES" -> POURCENTAGE;
      case "LIBELLE_EVALUATION_EN_DOUBLE" -> LIBELLE_EVALUATION;
      case "ANNEE_NON_MODIFIABLE" -> SEMESTRE;
      default -> CODE_UE;
    };
  }

  private static String cleProgrammee(String codeUe, Niveau niveau, Semestre semestre) {
    return codeUe + "|" + niveau.getId() + "|" + semestre.getId();
  }

  // --- Rattachement ---

  private Contexte contexte(Long anneeId) {
    List<Semestre> semestres = referentiel.semestres(anneeId);
    Map<String, Semestre> parSemestre = parCle(semestres, Semestre::getLibelle);
    semestres.forEach(s -> parSemestre.putIfAbsent(String.valueOf(s.getRang()), s));
    Set<String> programmees = new HashSet<>();
    referentiel.maquettes(anneeId).forEach(m -> programmees.add(
        cleProgrammee(cle(m.getUe().getCodeUE()), m.getNiveau(), m.getSemestre())));
    return new Contexte(parSemestre, parCle(referentiel.niveaux(), Niveau::getCode),
        parCle(referentiel.filieres(), Filiere::getCode),
        parCle(referentiel.specialites(), Specialite::getCode),
        parCle(referentiel.ues(), UE::getCodeUE), parCle(referentiel.ecs(), EC::getCodeEC),
        programmees);
  }

  /** Référentiel utile à un fichier, chargé une fois. */
  private record Contexte(Map<String, Semestre> semestres, Map<String, Niveau> niveaux,
      Map<String, Filiere> filieres, Map<String, Specialite> specialites, Map<String, UE> ues,
      Map<String, EC> ecs, Set<String> programmees) {}

  /** Ligne lue et rattachée. */
  private record LigneMaquette(int numero, Semestre semestre, Niveau niveau, Filiere filiere,
      Specialite specialite, String codeUe, String libelleUe, String codeEc, String libelleEc,
      int credits, NatureEvaluation nature, String libelleEvaluation, BigDecimal pourcentage,
      boolean obligatoire) {}

  /** Lignes d'une même UE qui se contredisent. */
  private static final class Incoherence extends RuntimeException {

    private final String colonne;
    private final String code;

    Incoherence(String colonne, String code, String message) {
      super(message);
      this.colonne = colonne;
      this.code = code;
    }
  }
}
