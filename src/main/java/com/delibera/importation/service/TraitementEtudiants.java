package com.delibera.importation.service;

import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.EtudiantRepository;
import com.delibera.importation.repository.InscriptionAnnuelleRepository;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.Classe;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.domaine.Specialite;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Étudiants et inscriptions annuelles (type {@code ETUDIANTS_INSCRIPTIONS}, lot 2 de M5).
 *
 * <p>Chaque ligne rattache un étudiant (par son matricule) à l'année de l'import, dans un niveau
 * et une filière, et éventuellement une spécialité et une classe, désignés par leurs codes (la
 * classe par son libellé). Un étudiant inconnu est créé ; un étudiant connu est repris tel quel.
 * Une inscription existante n'est jamais modifiée (une seule par étudiant et par année).
 */
@Component
class TraitementEtudiants implements TraitementImport {

  static final String NIVEAU_INCONNU = "NIVEAU_INCONNU";
  static final String FILIERE_INCONNUE = "FILIERE_INCONNUE";
  static final String SPECIALITE_INCONNUE = "SPECIALITE_INCONNUE";
  static final String CLASSE_INCONNUE = "CLASSE_INCONNUE";
  static final String STATUT_INSCRIPTION_INCONNU = "STATUT_INSCRIPTION_INCONNU";
  static final String DATE_INVALIDE = "DATE_INVALIDE";
  static final String VALEUR_TROP_LONGUE = "VALEUR_TROP_LONGUE";
  static final String DOUBLON_FICHIER = "DOUBLON_FICHIER";
  static final String ETUDIANT_DIFFERENT = "ETUDIANT_DIFFERENT";
  static final String INSCRIPTION_EXISTANTE = "INSCRIPTION_EXISTANTE";
  static final String HORS_PERIMETRE = "HORS_PERIMETRE";

  private static final String MATRICULE = "matricule";
  private static final String NOM = "nom";
  private static final String PRENOM = "prenom";
  private static final String NIVEAU = "niveau";
  private static final String FILIERE = "filiere";
  private static final String SPECIALITE = "specialite";
  private static final String CLASSE = "classe";
  private static final String STATUT = "statut";
  private static final String DATE_INSCRIPTION = "date_inscription";

  /** Origine des dates Excel : un classeur peut livrer une date sous forme de numéro de jour. */
  private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);
  private static final Pattern NUMERO_JOUR = Pattern.compile("\\d{4,5}(\\.0+)?");
  private static final DateTimeFormatter DATE_FRANCAISE =
      DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
  private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");

  private final ReferentielService referentiel;
  private final EtudiantRepository etudiants;
  private final InscriptionAnnuelleRepository inscriptions;
  private final ControleAccesService acces;

  TraitementEtudiants(ReferentielService referentiel, EtudiantRepository etudiants,
      InscriptionAnnuelleRepository inscriptions, ControleAccesService acces) {
    this.referentiel = referentiel;
    this.etudiants = etudiants;
    this.inscriptions = inscriptions;
    this.acces = acces;
  }

  @Override
  public TypeDonneesImport type() {
    return TypeDonneesImport.ETUDIANTS_INSCRIPTIONS;
  }

  @Override
  public List<AnomalieVue> controler(Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    Set<String> vus = new HashSet<>();
    Map<Long, Boolean> perimetre = new HashMap<>();
    List<AnomalieVue> anomalies = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      Controle controle = new Controle(ligne.numero(), anomalies);
      controlerEtudiant(contexte, ligne, vus, controle);
      controlerInscription(contexte, ligne, perimetre, controle);
    }
    return anomalies;
  }

  @Override
  public int enregistrer(Long importId, Long anneeId, List<LigneImport> lignes) {
    Contexte contexte = contexte(anneeId, lignes);
    Map<String, Etudiant> connus = new HashMap<>(contexte.etudiants());
    List<InscriptionAnnuelle> nouvelles = new ArrayList<>();
    for (LigneImport ligne : lignes) {
      Etudiant etudiant = connus.computeIfAbsent(ligne.valeur(MATRICULE), matricule ->
          etudiants.save(new Etudiant(matricule, ligne.valeur(NOM), ligne.valeur(PRENOM),
              importId)));
      Placement placement = new Placement(contexte.niveau(ligne.valeur(NIVEAU)),
          contexte.filiere(ligne.valeur(FILIERE)), contexte.specialite(ligne.valeur(SPECIALITE)),
          contexte.classe(ligne.valeur(CLASSE)));
      nouvelles.add(new InscriptionAnnuelle(etudiant, contexte.annee(), placement,
          statut(ligne.valeur(STATUT)).orElseThrow(),
          date(ligne.valeur(DATE_INSCRIPTION)).orElse(null), importId));
    }
    inscriptions.saveAll(nouvelles);
    return nouvelles.size();
  }

  // --- Contrôles d'une ligne ---

  private void controlerEtudiant(Contexte contexte, LigneImport ligne, Set<String> vus,
      Controle controle) {
    String matricule = ligne.valeur(MATRICULE);
    controle.longueur(MATRICULE, matricule, Etudiant.LONGUEUR_MATRICULE);
    controle.longueur(NOM, ligne.valeur(NOM), Etudiant.LONGUEUR_NOM);
    controle.longueur(PRENOM, ligne.valeur(PRENOM), Etudiant.LONGUEUR_NOM);
    if (matricule.isEmpty()) {
      return;
    }
    if (!vus.add(matricule)) {
      controle.anomalie(MATRICULE, DOUBLON_FICHIER,
          "Le matricule " + matricule + " figure déjà plus haut dans le fichier.");
      return;
    }
    Etudiant connu = contexte.etudiants().get(matricule);
    if (connu != null && !memePersonne(connu, ligne)) {
      controle.anomalie(MATRICULE, ETUDIANT_DIFFERENT, "Le matricule " + matricule
          + " appartient déjà à " + connu.getNomComplet() + " : vérifier le matricule.");
    }
    if (contexte.inscrits().contains(matricule)) {
      controle.anomalie(MATRICULE, INSCRIPTION_EXISTANTE, "L'étudiant " + matricule
          + " a déjà une inscription pour cette année.");
    }
  }

  private void controlerInscription(Contexte contexte, LigneImport ligne,
      Map<Long, Boolean> perimetre, Controle controle) {
    String statut = ligne.valeur(STATUT);
    if (!statut.isEmpty() && statut(statut).isEmpty()) {
      controle.anomalie(STATUT, STATUT_INSCRIPTION_INCONNU, "Statut inconnu : " + statut
          + " (attendu : NOUVEAU, PASSANT ou REDOUBLANT).");
    }
    String date = ligne.valeur(DATE_INSCRIPTION);
    if (!date.isEmpty() && date(date).isEmpty()) {
      controle.anomalie(DATE_INSCRIPTION, DATE_INVALIDE, "Date illisible : " + date
          + " (attendu : AAAA-MM-JJ ou JJ/MM/AAAA).");
    }
    Niveau niveau = controle.reference(NIVEAU, ligne, contexte::niveau, NIVEAU_INCONNU,
        "Niveau inconnu dans l'école : ");
    Filiere filiere = controle.reference(FILIERE, ligne, contexte::filiere, FILIERE_INCONNUE,
        "Filière inconnue dans l'école : ");
    Specialite specialite = controle.reference(SPECIALITE, ligne, contexte::specialite,
        SPECIALITE_INCONNUE, "Spécialité inconnue dans l'école : ");
    Classe classe = controle.reference(CLASSE, ligne, contexte::classe, CLASSE_INCONNUE,
        "Classe inconnue pour cette année : ");
    boolean referencesConnues = (specialite != null || ligne.valeur(SPECIALITE).isEmpty())
        && (classe != null || ligne.valeur(CLASSE).isEmpty());
    if (niveau != null && filiere != null && referencesConnues) {
      try {
        InscriptionAnnuelle.verifier(contexte.annee(),
            new Placement(niveau, filiere, specialite, classe));
      } catch (RegleMetierException e) {
        controle.anomalie(colonneDe(e.getCode()), e.getCode(), e.getMessage());
      }
    }
    if (niveau != null && !perimetre.computeIfAbsent(niveau.getId(), id -> autorise(niveau))) {
      controle.anomalie(NIVEAU, HORS_PERIMETRE, "Le niveau " + niveau.getCode()
          + " est hors de votre périmètre d'import.");
    }
  }

  /** A8 : DONNEES_IMPORTER sur le niveau des données (SPEC M5, section 3). */
  private boolean autorise(Niveau niveau) {
    try {
      acces.verifier(TypeDonneesImport.Permissions.DONNEES_IMPORTER,
          Cible.niveau(null, niveau.getCycle().getId(), niveau.getId()));
      return true;
    } catch (AccesRefuseException e) {
      return false;
    }
  }

  private static String colonneDe(String code) {
    return switch (code) {
      case InscriptionAnnuelle.SPECIALITE_HORS_FILIERE -> SPECIALITE;
      case InscriptionAnnuelle.CLASSE_INCOHERENTE -> CLASSE;
      default -> FILIERE;
    };
  }

  private static boolean memePersonne(Etudiant etudiant, LigneImport ligne) {
    return normaliser(etudiant.getNom()).equals(normaliser(ligne.valeur(NOM)))
        && normaliser(etudiant.getPrenom()).equals(normaliser(ligne.valeur(PRENOM)));
  }

  /** Sans accents, sans casse, espaces réduits : « Éloïse  N'DIAYE » = « eloise n'diaye ». */
  static String normaliser(String texte) {
    String sansAccents = DIACRITIQUES.matcher(Normalizer.normalize(texte, Normalizer.Form.NFD))
        .replaceAll("");
    return sansAccents.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
  }

  static Optional<StatutInscription> statut(String valeur) {
    try {
      return Optional.of(StatutInscription.valueOf(valeur.strip().toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  /** AAAA-MM-JJ, JJ/MM/AAAA, ou numéro de jour d'une cellule de date Excel. */
  static Optional<LocalDate> date(String valeur) {
    String texte = valeur.strip();
    if (texte.isEmpty()) {
      return Optional.empty();
    }
    if (NUMERO_JOUR.matcher(texte).matches()) {
      return Optional.of(ORIGINE_EXCEL.plusDays(Long.parseLong(texte.split("\\.")[0])));
    }
    for (DateTimeFormatter format : List.of(DateTimeFormatter.ISO_LOCAL_DATE, DATE_FRANCAISE)) {
      try {
        return Optional.of(LocalDate.parse(texte, format));
      } catch (DateTimeParseException e) {
        // format suivant
      }
    }
    return Optional.empty();
  }

  // --- Rattachement ---

  private Contexte contexte(Long anneeId, List<LigneImport> lignes) {
    Set<String> matricules = lignes.stream().map(l -> l.valeur(MATRICULE))
        .filter(m -> !m.isEmpty()).collect(Collectors.toSet());
    Map<String, Etudiant> connus = matricules.isEmpty() ? Map.of()
        : etudiants.findByMatriculeIn(matricules).stream()
            .collect(Collectors.toMap(Etudiant::getMatricule, Function.identity()));
    Set<String> inscrits = matricules.isEmpty() ? Set.of()
        : Set.copyOf(inscriptions.matriculesInscrits(anneeId, matricules));
    return new Contexte(referentiel.anneeParId(anneeId),
        parCle(referentiel.niveaux(), Niveau::getCode),
        parCle(referentiel.filieres(), Filiere::getCode),
        parCle(referentiel.specialites(), Specialite::getCode),
        parCle(referentiel.classes(anneeId), Classe::getLibelle), connus, inscrits);
  }

  private static <T> Map<String, T> parCle(Collection<T> objets, Function<T, String> cle) {
    Map<String, T> parCle = new HashMap<>();
    objets.forEach(o -> parCle.putIfAbsent(cle(cle.apply(o)), o));
    return parCle;
  }

  /** Codes et libellés sont rapprochés sans tenir compte de la casse ni des espaces autour. */
  private static String cle(String valeur) {
    return valeur.strip().toUpperCase(Locale.ROOT);
  }

  /** Référentiel et étudiants utiles à un fichier, chargés une fois. */
  private record Contexte(AnneeAcademique annee, Map<String, Niveau> niveaux,
      Map<String, Filiere> filieres, Map<String, Specialite> specialites,
      Map<String, Classe> classes, Map<String, Etudiant> etudiants, Set<String> inscrits) {

    Niveau niveau(String code) {
      return niveaux.get(cle(code));
    }

    Filiere filiere(String code) {
      return filieres.get(cle(code));
    }

    Specialite specialite(String code) {
      return code.isEmpty() ? null : specialites.get(cle(code));
    }

    Classe classe(String libelle) {
      return libelle.isEmpty() ? null : classes.get(cle(libelle));
    }
  }

  /** Anomalies d'une ligne. */
  private record Controle(int ligne, List<AnomalieVue> anomalies) {

    void anomalie(String colonne, String code, String message) {
      anomalies.add(new AnomalieVue(ligne, colonne, code, message));
    }

    void longueur(String colonne, String valeur, int maximum) {
      if (valeur.length() > maximum) {
        anomalie(colonne, VALEUR_TROP_LONGUE, "Valeur trop longue pour " + colonne + " : "
            + maximum + " caractères au plus.");
      }
    }

    /** Objet désigné par la colonne ; nul et signalé s'il est inconnu, nul si la case est vide. */
    <T> T reference(String colonne, LigneImport ligneImport, Function<String, T> recherche,
        String code, String message) {
      String valeur = ligneImport.valeur(colonne);
      if (valeur.isEmpty()) {
        return null;
      }
      T objet = recherche.apply(valeur);
      if (objet == null) {
        anomalie(colonne, code, message + valeur + ".");
      }
      return objet;
    }
  }
}
