package com.delibera.importation.service;

import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.importation.domaine.ColonneModele;
import com.delibera.importation.domaine.CorrectionImport;
import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.domaine.StatutImport;
import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.repository.CorrectionImportRepository;
import com.delibera.importation.repository.ImportFichierRepository;
import com.delibera.importation.service.JournalImport.CelluleCorrigee;
import com.delibera.importation.service.LectureFichier.LigneLue;
import com.delibera.importation.service.LectureFichier.Tableau;
import com.delibera.importation.service.TraitementImport.LigneImport;
import com.delibera.importation.service.VuesImport.AnomalieVue;
import com.delibera.importation.service.VuesImport.ApercuImport;
import com.delibera.importation.service.VuesImport.ColonneVue;
import com.delibera.importation.service.VuesImport.CorrectionSaisie;
import com.delibera.importation.service.VuesImport.DonneesCorrection;
import com.delibera.importation.service.VuesImport.DonneesValidation;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import com.delibera.importation.service.VuesImport.ImportVue;
import com.delibera.importation.service.VuesImport.LigneApercu;
import com.delibera.importation.service.VuesImport.LigneCorrigee;
import com.delibera.importation.service.VuesImport.RapportImport;
import com.delibera.referentiel.domaine.AnneeAcademique;
import com.delibera.referentiel.domaine.StatutAnnee;
import com.delibera.referentiel.service.ReferentielService;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Implémentation de {@link ImportService}. */
@Service
@Transactional(readOnly = true)
class ImportServiceImpl implements ImportService {

  static final String ANNEE_NON_OUVERTE = "ANNEE_NON_OUVERTE";
  static final String TYPE_NON_DISPONIBLE = "TYPE_NON_DISPONIBLE";
  static final String VALEUR_OBLIGATOIRE = "VALEUR_OBLIGATOIRE";
  static final String CORRECTION_INVALIDE = "CORRECTION_INVALIDE";

  /** Cellules corrigées au plus dans un même aperçu (décision 0049). */
  static final int CORRECTIONS_MAX = 2000;

  /** Lignes du fichier renvoyées dans l'aperçu. */
  static final int LIGNES_APERCU = 20;

  private static final int NOM_FICHIER_MAX = 255;

  private final ImportFichierRepository imports;
  private final CorrectionImportRepository corrections;
  private final ReferentielService referentiel;
  private final LectureFichier lecture;
  private final ModelesImport modeles;
  private final Map<TypeDonneesImport, TraitementImport> traitements;
  private final JournalImport journal;
  private final Clock horloge;

  @Autowired
  ImportServiceImpl(ImportFichierRepository imports, CorrectionImportRepository corrections,
      ReferentielService referentiel, LectureFichier lecture, ModelesImport modeles,
      ObjectProvider<TraitementImport> traitements, JournalImport journal) {
    this(imports, corrections, referentiel, lecture, modeles,
        traitements.orderedStream().toList(), journal, Clock.systemUTC());
  }

  ImportServiceImpl(ImportFichierRepository imports, CorrectionImportRepository corrections,
      ReferentielService referentiel, LectureFichier lecture, ModelesImport modeles,
      List<TraitementImport> traitements, JournalImport journal, Clock horloge) {
    this.imports = imports;
    this.corrections = corrections;
    this.referentiel = referentiel;
    this.lecture = lecture;
    this.modeles = modeles;
    this.traitements = new EnumMap<>(TypeDonneesImport.class);
    traitements.forEach(t -> this.traitements.put(t.type(), t));
    this.journal = journal;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public ApercuImport analyser(MultipartFile fichier, TypeDonneesImport type, Long anneeId) {
    exigerAnneeOuverte(anneeId);
    byte[] contenu = contenu(fichier);
    String nomFichier = nomFichier(fichier.getOriginalFilename());
    Tableau tableau = lecture.lire(nomFichier, contenu);
    List<ColonneModele> colonnes = type.getColonnes();
    Map<String, String> correspondance =
        CorrespondanceColonnes.proposer(tableau.entetes(), colonnes);
    List<String> manquantes = CorrespondanceColonnes.manquantes(correspondance, colonnes);
    // Avec des colonnes obligatoires manquantes, chaque ligne serait en anomalie : le
    // gestionnaire doit d'abord compléter la correspondance.
    List<AnomalieVue> anomalies = manquantes.isEmpty()
        ? controler(type, anneeId, CorrespondanceColonnes.lignes(tableau, correspondance))
        : List.of();
    String empreinte = empreinte(contenu);
    boolean dejaImporte = imports.existsByEmpreinteSha256AndStatut(empreinte,
        StatutImport.VALIDE);
    ImportFichier enAttente = imports.save(new ImportFichier(anneeId, type, nomFichier,
        empreinte, contenu, tableau.lignes().size(), lignesEnAnomalie(anomalies).size(),
        LocalDateTime.now(horloge)));
    journal.analyse(ImportVue.de(enAttente));
    return new ApercuImport(enAttente.getId(), type, nomFichier, anneeId, tableau.entetes(),
        colonnes.stream().map(ColonneVue::de).toList(), correspondance, manquantes,
        tableau.lignes().stream().limit(LIGNES_APERCU)
            .map(l -> new LigneApercu(l.numero(), l.valeurs())).toList(),
        tableau.lignes().size(), anomalies, dejaImporte, enAttente.expireLe(), 0);
  }

  @Override
  public Page<LigneCorrigee> lignes(Long importId, Map<String, String> correspondance,
      boolean anomaliesSeulement, Pageable page) {
    ImportFichier fichier = enAttente(importId);
    Etat etat = etat(fichier, correspondance);
    Map<Integer, List<AnomalieVue>> anomalies = new HashMap<>();
    etat.anomalies().forEach(a ->
        anomalies.computeIfAbsent(a.ligne(), l -> new ArrayList<>()).add(a));
    Map<Integer, Map<Integer, String>> corrigees = CorrectionsApercu.parLigne(etat.corrections());
    Map<Integer, LigneLue> fichierParLigne = new HashMap<>();
    etat.brut().lignes().forEach(l -> fichierParLigne.put(l.numero(), l));
    List<LigneLue> retenues = etat.tableau().lignes().stream()
        .filter(l -> !anomaliesSeulement || anomalies.containsKey(l.numero())).toList();
    int debut = (int) Math.min(page.getOffset(), retenues.size());
    int fin = Math.min(debut + page.getPageSize(), retenues.size());
    List<LigneCorrigee> contenu = retenues.subList(debut, fin).stream().map(l -> {
      Map<Integer, String> origine = new LinkedHashMap<>();
      corrigees.getOrDefault(l.numero(), Map.of()).keySet().stream().sorted().forEach(c ->
          origine.put(c, CorrectionsApercu.valeur(fichierParLigne.get(l.numero()), c)));
      return new LigneCorrigee(l.numero(), l.valeurs(), origine,
          anomalies.getOrDefault(l.numero(), List.of()));
    }).toList();
    return new PageImpl<>(contenu, page, retenues.size());
  }

  @Override
  @Transactional
  public ApercuImport corriger(Long importId, DonneesCorrection donnees) {
    ImportFichier fichier = enAttente(importId);
    Tableau brut = lecture.lire(fichier.getNomFichier(), fichier.getContenu());
    Map<Integer, LigneLue> parLigne = new HashMap<>();
    brut.lignes().forEach(l -> parLigne.put(l.numero(), l));
    Map<String, CorrectionImport> existantes = new HashMap<>();
    corrections.findByImportIdOrderByLigneAscColonneAsc(importId)
        .forEach(c -> existantes.put(c.getLigne() + ":" + c.getColonne(), c));
    List<CelluleCorrigee> cellules = new ArrayList<>();
    for (CorrectionSaisie saisie : donnees.corrections()) {
      LigneLue ligne = parLigne.get(saisie.ligne());
      if (ligne == null || saisie.colonne() >= brut.entetes().size()) {
        throw new RegleMetierException(CORRECTION_INVALIDE, "La cellule ligne " + saisie.ligne()
            + ", colonne " + (saisie.colonne() + 1) + " n'existe pas dans le fichier.");
      }
      String valeur = saisie.valeur().strip();
      String cle = saisie.ligne() + ":" + saisie.colonne();
      CorrectionImport existante = existantes.get(cle);
      if (valeur.equals(CorrectionsApercu.valeur(ligne, saisie.colonne()).strip())) {
        // Retour à la valeur du fichier : la correction est annulée.
        if (existante != null) {
          corrections.delete(existante);
          existantes.remove(cle);
        }
      } else if (existante != null) {
        existante.remplacer(valeur);
      } else {
        existantes.put(cle, corrections.save(
            new CorrectionImport(importId, saisie.ligne(), saisie.colonne(), valeur)));
      }
      cellules.add(new CelluleCorrigee(saisie.ligne(), brut.entetes().get(saisie.colonne())));
    }
    if (existantes.size() > CORRECTIONS_MAX) {
      throw new RegleMetierException(CORRECTION_INVALIDE, "Plus de " + CORRECTIONS_MAX
          + " cellules corrigées : corrigez plutôt le fichier, puis téléversez-le à nouveau.");
    }
    corrections.flush();
    fichier.compterCorrections(existantes.size());
    journal.corrige(ImportVue.de(fichier), cellules);
    Etat etat = etat(fichier, donnees.correspondance());
    return new ApercuImport(fichier.getId(), fichier.getTypeDonnees(), fichier.getNomFichier(),
        fichier.getAnneeId(), etat.tableau().entetes(),
        fichier.getTypeDonnees().getColonnes().stream().map(ColonneVue::de).toList(),
        etat.correspondance(), etat.manquantes(),
        etat.tableau().lignes().stream().limit(LIGNES_APERCU)
            .map(l -> new LigneApercu(l.numero(), l.valeurs())).toList(),
        etat.tableau().lignes().size(), etat.anomalies(),
        imports.existsByEmpreinteSha256AndStatut(fichier.getEmpreinteSha256(),
            StatutImport.VALIDE),
        fichier.expireLe(), existantes.size());
  }

  /** Aperçu en attente de l'école, encore validable. */
  private ImportFichier enAttente(Long importId) {
    ImportFichier fichier = imports.findById(importId)
        .filter(f -> f.appartientA(ecoleCourante()))
        .orElseThrow(() -> new RessourceIntrouvableException("Import", importId));
    fichier.verifierValidable(LocalDateTime.now(horloge));
    return fichier;
  }

  /** Fichier lu, corrections appliquées, et anomalies avec la correspondance demandée. */
  private Etat etat(ImportFichier fichier, Map<String, String> demandee) {
    TypeDonneesImport type = fichier.getTypeDonnees();
    Tableau brut = lecture.lire(fichier.getNomFichier(), fichier.getContenu());
    List<CorrectionImport> liste =
        corrections.findByImportIdOrderByLigneAscColonneAsc(fichier.getId());
    Tableau tableau = CorrectionsApercu.appliquer(brut, liste);
    Map<String, String> correspondance = demandee.isEmpty()
        ? CorrespondanceColonnes.proposer(tableau.entetes(), type.getColonnes())
        : demandee;
    if (!demandee.isEmpty()) {
      CorrespondanceColonnes.verifier(correspondance, tableau.entetes(), type.getColonnes());
    }
    List<String> manquantes = CorrespondanceColonnes.manquantes(correspondance,
        type.getColonnes());
    List<AnomalieVue> anomalies = manquantes.isEmpty()
        ? controler(type, fichier.getAnneeId(),
            CorrespondanceColonnes.lignes(tableau, correspondance))
        : List.of();
    return new Etat(brut, tableau, liste, correspondance, manquantes, anomalies);
  }

  private record Etat(Tableau brut, Tableau tableau, List<CorrectionImport> corrections,
      Map<String, String> correspondance, List<String> manquantes,
      List<AnomalieVue> anomalies) {}

  @Override
  @Transactional
  public RapportImport importer(Long importId, DonneesValidation donnees) {
    ImportFichier fichier = imports.findById(importId)
        .filter(f -> f.appartientA(ecoleCourante()))
        .orElseThrow(() -> new RessourceIntrouvableException("Import", importId));
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    fichier.verifierValidable(maintenant);
    exigerAnneeOuverte(fichier.getAnneeId());
    TypeDonneesImport type = fichier.getTypeDonnees();
    // Cellules corrigées dans l'aperçu (décision 0049) : elles remplacent celles du fichier.
    Tableau tableau = CorrectionsApercu.appliquer(
        lecture.lire(fichier.getNomFichier(), fichier.getContenu()),
        corrections.findByImportIdOrderByLigneAscColonneAsc(importId));
    Map<String, String> correspondance = donnees.correspondance().isEmpty()
        ? CorrespondanceColonnes.proposer(tableau.entetes(), type.getColonnes())
        : donnees.correspondance();
    CorrespondanceColonnes.verifier(correspondance, tableau.entetes(), type.getColonnes());
    TraitementImport traitement = traitement(type).orElseThrow(() ->
        new RegleMetierException(TYPE_NON_DISPONIBLE, "L'enregistrement des données « "
            + type.getLibelle() + " » n'est pas encore disponible."));

    List<LigneImport> lignes = CorrespondanceColonnes.lignes(tableau, correspondance);
    List<LigneImport> considerees = lignes.stream()
        .filter(l -> !donnees.lignesExclues().contains(l.numero())).toList();
    int exclues = lignes.size() - considerees.size();
    List<AnomalieVue> anomalies = controler(type, fichier.getAnneeId(), considerees);
    Set<Integer> enAnomalie = lignesEnAnomalie(anomalies);
    List<LigneImport> retenues = considerees.stream()
        .filter(l -> !enAnomalie.contains(l.numero())).toList();
    int importees = retenues.isEmpty() ? 0
        : traitement.enregistrer(importId, fichier.getAnneeId(), retenues);

    ImportVue avant = ImportVue.de(fichier);
    fichier.valider(importees, exclues, enAnomalie.size(), maintenant);
    // Les corrections partent avec le contenu du fichier (décision 0009) ; leur nombre reste.
    corrections.supprimerDe(importId);
    journal.valide(avant, ImportVue.de(fichier));
    return new RapportImport(importId, lignes.size(), importees, exclues, enAnomalie.size(),
        anomalies);
  }

  @Override
  public Page<ImportVue> lister(TypeDonneesImport type, Long anneeId, Pageable page) {
    Set<TypeDonneesImport> autorises = AutorisationsImport.typesAutorises(
        SecurityContextHolder.getContext().getAuthentication());
    return imports.rechercher(autorises, type, anneeId, page).map(ImportVue::de);
  }

  @Override
  public ImportVue lire(Long importId) {
    return imports.resume(importId).map(ImportVue::de)
        .orElseThrow(() -> new RessourceIntrouvableException("Import", importId));
  }

  @Override
  public FichierModele modele(TypeDonneesImport type, FormatModele format) {
    return modeles.modele(type, format);
  }

  /** Contrôles communs (valeurs obligatoires), puis ceux du type de données s'il est traité. */
  private List<AnomalieVue> controler(TypeDonneesImport type, Long anneeId,
      List<LigneImport> lignes) {
    List<AnomalieVue> anomalies = new ArrayList<>();
    List<ColonneModele> obligatoires = type.getColonnes().stream()
        .filter(ColonneModele::obligatoire).toList();
    for (LigneImport ligne : lignes) {
      for (ColonneModele colonne : obligatoires) {
        if (ligne.valeur(colonne.nom()).isBlank()) {
          anomalies.add(new AnomalieVue(ligne.numero(), colonne.nom(), VALEUR_OBLIGATOIRE,
              "Valeur obligatoire absente : " + colonne.nom() + "."));
        }
      }
    }
    traitement(type).ifPresent(t -> anomalies.addAll(t.controler(anneeId, lignes)));
    anomalies.sort(Comparator.comparingInt(AnomalieVue::ligne));
    return anomalies;
  }

  private Optional<TraitementImport> traitement(TypeDonneesImport type) {
    return Optional.ofNullable(traitements.get(type));
  }

  /** Préconditions de CU03 et CU07 : l'année existe dans l'école et elle est ouverte. */
  private void exigerAnneeOuverte(Long anneeId) {
    AnneeAcademique annee = referentiel.anneeParId(anneeId);
    if (!annee.appartientA(ecoleCourante())) {
      throw new RessourceIntrouvableException("Année académique", anneeId);
    }
    if (annee.getStatut() != StatutAnnee.OUVERTE) {
      throw new RegleMetierException(ANNEE_NON_OUVERTE, "L'année " + annee.getCode()
          + " n'est pas ouverte : les imports ne sont possibles que sur une année ouverte.");
    }
  }

  /**
   * École de l'utilisateur. Le filtre d'isolation ne s'applique pas à un objet déjà présent dans
   * la session : le service vérifie aussi l'école des objets qu'il charge par identifiant, pour
   * qu'un objet d'une autre école reste introuvable (BNF12).
   */
  private static Long ecoleCourante() {
    return ContexteEcole.ecoleCourante().orElse(ContexteEcole.AUCUNE_ECOLE);
  }

  private static Set<Integer> lignesEnAnomalie(List<AnomalieVue> anomalies) {
    Set<Integer> lignes = new TreeSet<>();
    anomalies.forEach(a -> lignes.add(a.ligne()));
    return lignes;
  }

  private static byte[] contenu(MultipartFile fichier) {
    try {
      return fichier.getBytes();
    } catch (IOException e) {
      throw new RegleMetierException(LectureFichier.FICHIER_ILLISIBLE,
          "Le fichier n'a pas pu être lu : téléversez-le à nouveau.");
    }
  }

  /** Nom du fichier sans chemin, 255 caractères au plus. */
  static String nomFichier(String nomOriginal) {
    if (nomOriginal == null || nomOriginal.isBlank()) {
      return "fichier";
    }
    String nom = nomOriginal.substring(
        Math.max(nomOriginal.lastIndexOf('/'), nomOriginal.lastIndexOf('\\')) + 1).strip();
    if (nom.isEmpty()) {
      return "fichier";
    }
    return nom.length() <= NOM_FICHIER_MAX ? nom : nom.substring(nom.length() - NOM_FICHIER_MAX);
  }

  private static String empreinte(byte[] contenu) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponible", e);
    }
  }
}
