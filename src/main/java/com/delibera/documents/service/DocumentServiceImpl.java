package com.delibera.documents.service;

import com.delibera.audit.service.AuditService;
import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.deliberation.domaine.StatutDeliberation;
import com.delibera.deliberation.service.ClotureService;
import com.delibera.deliberation.service.DeliberationService;
import com.delibera.deliberation.service.DonneesPV;
import com.delibera.deliberation.service.DonneesReleve;
import com.delibera.deliberation.service.DossierService;
import com.delibera.deliberation.service.PorteeDeliberation;
import com.delibera.deliberation.service.ResultatsDeliberation;
import com.delibera.documents.domaine.ProcesVerbal;
import com.delibera.documents.repository.ProcesVerbalRepository;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.Logo;
import com.delibera.ecole.service.TailleLogo;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeNotification;
import com.delibera.notification.service.ClocheService;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ControleAccesService;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Procès-verbaux (CU09, décision 0025). M8 met en page les données préparées par M7
 * ({@link DonneesPV}), sans recalcul ; M7 n'appelle pas M8.
 */
@Service
@Transactional(readOnly = true)
class DocumentServiceImpl implements DocumentService {

  static final String PV_GENERER = "PV_GENERER";
  static final String DOSSIER_CONSULTER = "DOSSIER_CONSULTER";
  static final String STATS_CONSULTER = "STATS_CONSULTER";
  static final String PV_DEJA_SIGNE = "PV_DEJA_SIGNE";
  static final String PV_ALTERE = "PV_ALTERE";
  static final String LISTE_INCONNUE = "LISTE_INCONNUE";
  static final String LISTES_INDISPONIBLES = "LISTES_INDISPONIBLES";
  static final String FORMAT_INCONNU = "FORMAT_INCONNU";
  private static final String PDF = "application/pdf";
  private static final String XLSX =
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
  private static final String FUSEAU_PAR_DEFAUT = "Africa/Douala";

  /** Statuts où le PV se signe (décision 0025) : en séance et après la clôture. */
  private static final Set<StatutDeliberation> SIGNABLE =
      EnumSet.of(StatutDeliberation.EN_SEANCE, StatutDeliberation.CLOTUREE);

  /** Services appelés. */
  record Dependances(ProcesVerbalRepository pvs, DeliberationService deliberations,
      ClotureService cloture, DossierService dossiers, ControleAccesService acces,
      EcoleService ecoles, ComptesJury comptes, AuditService audit, StockageDocuments stockage,
      RenduPdf rendu, ClocheService cloche) {}

  private final Dependances d;
  private final Clock horloge;

  @Autowired
  DocumentServiceImpl(ProcesVerbalRepository pvs, DeliberationService deliberations,
      ClotureService cloture, DossierService dossiers, ControleAccesService acces,
      EcoleService ecoles, ComptesJury comptes, AuditService audit, StockageDocuments stockage,
      RenduPdf rendu, ClocheService cloche) {
    this(new Dependances(pvs, deliberations, cloture, dossiers, acces, ecoles, comptes, audit,
        stockage, rendu, cloche), Clock.systemUTC());
  }

  DocumentServiceImpl(Dependances dependances, Clock horloge) {
    this.d = dependances;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public ProcesVerbalVue genererPV(Long deliberationId) {
    PorteeDeliberation portee = d.deliberations().portee(deliberationId);
    d.acces().verifier(PV_GENERER, cible(portee));
    DonneesPV donnees = d.cloture().donneesPV(deliberationId);
    String empreinteContenu = Empreintes.contenu(donnees);
    Optional<ProcesVerbal> derniere =
        d.pvs().findFirstByDeliberationIdOrderByVersionDesc(deliberationId);
    if (derniere.isPresent() && derniere.get().estSigne()
        && derniere.get().getEmpreinteContenu().equals(empreinteContenu)) {
      throw new RegleMetierException(PV_DEJA_SIGNE, "La version " + derniere.get().getVersion()
          + " du PV est signée et les résultats n'ont pas changé depuis.");
    }

    Optional<InfosEcole> ecole = ecole();
    ZoneId zone = zone(ecole);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    String numero = derniere.map(ProcesVerbal::getNumero)
        .orElseGet(() -> nouveauNumero(ecole, maintenant, zone));
    int version = derniere.map(pv -> pv.getVersion() + 1).orElse(1);
    boolean projet = !SIGNABLE.contains(portee.statut());

    Map<String, Object> variables = new HashMap<>();
    variables.put("d", donnees);
    variables.put("ecole", ecole.orElse(null));
    mettreLogo(variables, ecole);
    variables.put("numero", numero);
    variables.put("version", version);
    variables.put("projet", projet);
    variables.put("dateGeneration", maintenant);
    variables.put("empreinte", empreinteContenu);
    variables.put("f", new FormatsDocument(zone));
    variables.put("libelles", LIBELLES);
    byte[] pdf = d.rendu().pdf(RenduPdf.modele("pv",
        ecole.map(InfosEcole::sigle).orElse(null)), variables);

    String chemin = ContexteEcole.ecoleCourante().orElseThrow() + "/" + deliberationId + "/"
        + numero + "-v" + version + ".pdf";
    ProcesVerbal pv;
    try {
      pv = d.pvs().saveAndFlush(new ProcesVerbal(deliberationId, numero, version, projet,
          maintenant, utilisateurConnecte(), chemin, pdf.length, Empreintes.sha256(pdf),
          empreinteContenu));
    } catch (DataIntegrityViolationException concurrente) {
      throw new ConflitException("PV_EN_COURS", "Un autre PV de cette délibération vient "
          + "d'être généré : rechargez la liste des versions.");
    }
    d.stockage().ecrire(chemin, pdf);

    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("numero", numero);
    apres.put("version", version);
    apres.put("projet", projet);
    apres.put("empreinteSha256", pv.getEmpreinteSha256());
    apres.put("empreinteContenu", empreinteContenu);
    d.audit().journaliser("PV_GENERE", "ProcesVerbal", pv.getId(), deliberationId,
        numero + " version " + version + (projet ? " (projet)" : ""), null, null, apres);
    if (!projet) {
      // Seul le président signe : il est prévenu, sauf s'il a généré le PV lui-même (0039)
      d.cloche().notifier(portee.presidentId(), TypeNotification.PV_A_SIGNER, "PV à signer",
          "Le PV " + numero + " version " + version + " de " + portee.niveau() + " "
              + portee.annee() + " attend votre signature.", deliberationId);
    }
    return vue(pv);
  }

  @Override
  public List<ProcesVerbalVue> procesVerbaux(Long deliberationId) {
    PorteeDeliberation portee = d.deliberations().portee(deliberationId);
    verifierLecture(portee);
    List<ProcesVerbal> pvs = d.pvs().findByDeliberationIdOrderByVersionDesc(deliberationId);
    Map<Long, String> noms = noms(pvs.stream()
        .flatMap(pv -> Stream.of(pv.getGenerePar(), pv.getSignePar())));
    return pvs.stream().map(pv -> ProcesVerbalVue.de(pv, noms)).toList();
  }

  @Override
  public FichierDocument fichierPV(Long pvId) {
    ProcesVerbal pv = trouver(pvId);
    verifierLecture(d.deliberations().portee(pv.getDeliberationId()));
    return new FichierDocument(pv.getNumero() + "-v" + pv.getVersion() + ".pdf", PDF,
        lireIntact(pv));
  }

  @Override
  @Transactional
  public ProcesVerbalVue signerPV(Long pvId) {
    ProcesVerbal pv = trouver(pvId);
    PorteeDeliberation portee = d.deliberations().portee(pv.getDeliberationId());
    d.acces().verifier(PV_GENERER, cible(portee));
    Long utilisateur = utilisateurConnecte();
    if (!utilisateur.equals(portee.presidentId())) {
      throw new AccesRefuseException("Seul le président du jury signe le PV.");
    }
    if (!SIGNABLE.contains(portee.statut())) {
      throw new RegleMetierException(ProcesVerbal.PV_NON_SIGNABLE, "Le PV se signe pendant la "
          + "séance ou après la clôture.");
    }
    int derniere = d.pvs().findFirstByDeliberationIdOrderByVersionDesc(pv.getDeliberationId())
        .map(ProcesVerbal::getVersion).orElseThrow();
    if (pv.getVersion() != derniere) {
      throw new RegleMetierException(ProcesVerbal.PV_NON_SIGNABLE, "Seule la dernière version "
          + "du PV (version " + derniere + ") se signe.");
    }
    if (!pv.getEmpreinteContenu().equals(
        Empreintes.contenu(d.cloture().donneesPV(pv.getDeliberationId())))) {
      throw new RegleMetierException(ProcesVerbal.PV_NON_SIGNABLE, "Les résultats ont changé "
          + "depuis la génération de ce PV : générez une nouvelle version.");
    }
    lireIntact(pv);
    pv.signer(utilisateur, LocalDateTime.now(horloge));
    d.audit().journaliser("PV_SIGNE", "ProcesVerbal", pv.getId(), pv.getDeliberationId(),
        pv.getNumero() + " version " + pv.getVersion() + " signé", null, null,
        Map.of("numero", pv.getNumero(), "version", pv.getVersion(),
            "dateSignature", pv.getDateSignature(), "empreinteSha256", pv.getEmpreinteSha256()));
    return vue(pv);
  }

  @Override
  @Transactional
  public FichierDocument listes(Long deliberationId, EtatDecision etat, String format) {
    PorteeDeliberation portee = d.deliberations().portee(deliberationId);
    d.acces().verifier(PV_GENERER, cible(portee));
    boolean xlsx = format(format);
    if (etat != null && !ListesParDecision.ETATS.contains(etat)) {
      throw new RegleMetierException(LISTE_INCONNUE, etat == EtatDecision.ADMIS_APRES_RATTRAPAGE
          ? "Les admis après rattrapage figurent dans la liste des admis (ADMIS)."
          : "Pas de liste pour l'état " + etat + ".");
    }
    if (portee.statut() != StatutDeliberation.CLOTUREE) {
      throw new RegleMetierException(LISTES_INDISPONIBLES, "Les listes par décision se "
          + "génèrent après la clôture de la délibération.");
    }
    DonneesPV donnees = d.cloture().donneesPV(deliberationId);
    List<ListesParDecision.Liste> listes = ListesParDecision.construire(donnees,
        etat == null ? EnumSet.copyOf(ListesParDecision.ETATS) : EnumSet.of(etat));
    String contenu = Empreintes.contenu(donnees);
    Optional<ProcesVerbal> pv = d.pvs().findByDeliberationIdOrderByVersionDesc(deliberationId)
        .stream().filter(p -> p.estSigne() && p.getEmpreinteContenu().equals(contenu))
        .findFirst();
    Optional<InfosEcole> ecole = ecole();
    FormatsDocument formats = new FormatsDocument(zone(ecole));
    String arretee = "Liste arrêtée à la clôture du " + formats.heure(donnees.dateCloture())
        + pv.map(p -> " (PV n° " + p.getNumero() + ", version " + p.getVersion() + ")")
            .orElse(" (PV non signé)");

    byte[] octets;
    if (xlsx) {
      octets = ClasseurListes.ecrire(listes, "Délibération " + donnees.niveau() + " "
          + donnees.annee() + " · " + arretee);
    } else {
      Map<String, Object> variables = new HashMap<>();
      variables.put("d", donnees);
      variables.put("ecole", ecole.orElse(null));
      mettreLogo(variables, ecole);
      variables.put("listes", listes);
      variables.put("arretee", arretee);
      variables.put("dateGeneration", LocalDateTime.now(horloge));
      variables.put("f", formats);
      octets = d.rendu().pdf(RenduPdf.modele("listes",
          ecole.map(InfosEcole::sigle).orElse(null)), variables);
    }
    String nom = "listes-" + donnees.annee() + "-" + donnees.niveau()
        + (etat == null ? "" : "-" + etat.name().toLowerCase(Locale.ROOT))
        + (xlsx ? ".xlsx" : ".pdf");
    d.audit().journaliser("LISTES_GENEREES", "Deliberation", deliberationId, deliberationId,
        (etat == null ? "Listes par décision" : "Liste " + etat) + (xlsx ? " (XLSX)" : " (PDF)"),
        null, null, Map.of("etat", etat == null ? "TOUTES" : etat.name(),
            "format", xlsx ? "XLSX" : "PDF", "pv", pv.map(ProcesVerbal::getVersion).orElse(0)));
    return new FichierDocument(nom, xlsx ? XLSX : PDF, octets);
  }

  @Override
  public FichierDocument releve(Long situationId, Integer version) {
    return releve(d.dossiers().donneesReleve(situationId, version));
  }

  @Override
  public FichierDocument releveEtudiant(Long situationId) {
    return releve(d.dossiers().donneesRelevePourEtudiant(situationId));
  }

  private FichierDocument releve(DonneesReleve donnees) {
    Optional<ProcesVerbal> pv = d.pvs()
        .findByDeliberationIdOrderByVersionDesc(donnees.deliberationId()).stream()
        .filter(ProcesVerbal::estSigne).findFirst();
    Optional<InfosEcole> ecole = ecole();
    FormatsDocument formats = new FormatsDocument(zone(ecole));
    Map<String, Object> variables = new HashMap<>();
    variables.put("r", donnees);
    variables.put("ecole", ecole.orElse(null));
    mettreLogo(variables, ecole);
    variables.put("pv", pv.map(p -> "PV n° " + p.getNumero() + ", version " + p.getVersion()
        + ", signé le " + formats.jour(p.getDateSignature())).orElse("PV non signé"));
    variables.put("provisoire", donnees.statut() != StatutDeliberation.CLOTUREE);
    variables.put("totaux", donnees.semestres().stream()
        .map(s -> TotauxReleve.de(s.ues())).toList());
    variables.put("annee", TotauxReleve.annee(donnees.semestres()));
    variables.put("dateGeneration", LocalDateTime.now(horloge));
    variables.put("f", formats);
    variables.put("libelles", LIBELLES);
    variables.put("resultatsUE", RESULTATS_UE);
    byte[] pdf = d.rendu().pdf(RenduPdf.modele("releve",
        ecole.map(InfosEcole::sigle).orElse(null)), variables);
    return new FichierDocument("releve-" + donnees.matricule() + "-" + donnees.annee() + "-v"
        + donnees.version() + ".pdf", PDF, pdf);
  }

  @Override
  public Statistiques statistiques(Long anneeId, Long niveauId, Long filiereId) {
    return CalculStatistiques.calculer(accessibles(anneeId, niveauId), filiereId);
  }

  @Override
  public StatistiquesRattrapage statistiquesRattrapage(Long anneeId, Long niveauId,
      Long filiereId) {
    return CalculStatistiquesRattrapage.calculer(accessibles(anneeId, niveauId), filiereId);
  }

  @Override
  public StatistiquesJury statistiquesJury(Long anneeId, Long niveauId, Long filiereId) {
    return CalculStatistiquesJury.calculer(accessibles(anneeId, niveauId), filiereId);
  }

  @Override
  @Transactional
  public FichierDocument exporterStatistiques(Long anneeId, Long niveauId, Long filiereId) {
    List<ResultatsDeliberation> deliberations = accessibles(anneeId, niveauId);
    Statistiques stats = CalculStatistiques.calculer(deliberations, filiereId);
    List<ResultatsDeliberation> nominatives = deliberations.stream()
        .filter(r -> d.acces().estAutorise(DOSSIER_CONSULTER, cible(r))).toList();
    List<ClasseurStatistiques.DecisionJury> decisions = nominatives.isEmpty() ? null
        : nominatives.stream().flatMap(r -> r.resultats().stream()
            .filter(x -> x.decisionJury()
                && (filiereId == null || filiereId.equals(x.filiereId())))
            .map(x -> new ClasseurStatistiques.DecisionJury(r.annee(), r.niveau(), x)))
            .toList();
    FormatsDocument formats = new FormatsDocument(zone(ecole()));
    String source = "Délibérations : " + (deliberations.isEmpty() ? "aucune"
        : String.join(", ", deliberations.stream().map(r -> r.niveau() + " " + r.annee())
            .toList()))
        + " · généré par Délibéra le " + formats.heure(LocalDateTime.now(horloge))
        + (stats.provisoire() ? " · chiffres provisoires" : "");
    byte[] xlsx = ClasseurStatistiques.ecrire(stats, source, decisions);
    Map<String, Object> apres = new LinkedHashMap<>();
    apres.put("anneeId", anneeId);
    apres.put("niveauId", niveauId);
    apres.put("filiereId", filiereId);
    apres.put("deliberations", deliberations.stream().map(ResultatsDeliberation::id).toList());
    apres.put("decisionsDuJury", decisions != null);
    d.audit().journaliser("STATISTIQUES_EXPORTEES", "Statistiques", null, null,
        "Statistiques exportées (" + deliberations.size() + " délibération(s))", null, null,
        apres);
    return new FichierDocument("statistiques.xlsx", XLSX, xlsx);
  }

  /** Délibérations du filtre où l'utilisateur a STATS_CONSULTER (A8, par délibération). */
  private List<ResultatsDeliberation> accessibles(Long anneeId, Long niveauId) {
    List<ResultatsDeliberation> toutes = d.cloture().resultats(anneeId, niveauId);
    List<ResultatsDeliberation> accessibles = toutes.stream()
        .filter(r -> d.acces().estAutorise(STATS_CONSULTER, cible(r))).toList();
    if (accessibles.isEmpty() && !toutes.isEmpty()) {
      d.acces().verifier(STATS_CONSULTER, cible(toutes.getFirst()));
    }
    return accessibles;
  }

  private static Cible cible(ResultatsDeliberation r) {
    return Cible.deliberation(null, r.cycleId(), r.niveauId(), r.id());
  }

  // --- Outils ---

  /** Libellés des résultats d'UE du relevé. */
  static final Map<DonneesReleve.ResultatUE, String> RESULTATS_UE = Map.of(
      DonneesReleve.ResultatUE.VALIDEE, "Validée",
      DonneesReleve.ResultatUE.PARTIELLE, "Partielle (EC capitalisés)",
      DonneesReleve.ResultatUE.NON_VALIDEE, "Non validée",
      DonneesReleve.ResultatUE.INCOMPLETE, "Incomplète");

  /** Vrai pour XLSX, faux pour PDF (par défaut). */
  private static boolean format(String format) {
    if (format == null || format.isBlank() || format.equalsIgnoreCase("pdf")) {
      return false;
    }
    if (format.equalsIgnoreCase("xlsx")) {
      return true;
    }
    throw new RegleMetierException(FORMAT_INCONNU, "Format " + format + " inconnu : pdf ou "
        + "xlsx.");
  }

  /** Libellés des résultats, pour les modèles. */
  static final Map<EtatDecision, String> LIBELLES = Map.of(
      EtatDecision.ADMIS, "Admis",
      EtatDecision.ADMIS_APRES_RATTRAPAGE, "Admis après rattrapage",
      EtatDecision.SOUS_CONDITION, "Admis sous condition",
      EtatDecision.AJOURNE, "Ajourné",
      EtatDecision.BLOQUE_POUR_DETTE, "Bloqué pour dette",
      EtatDecision.A_DELIBERER, "À délibérer");

  private String nouveauNumero(Optional<InfosEcole> ecole, LocalDateTime maintenant,
      ZoneId zone) {
    int annee = maintenant.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).getYear();
    String prefixe = ecole.map(InfosEcole::sigle).orElse("ECOLE") + "-PV-" + annee + "-";
    return prefixe + "%04d".formatted(d.pvs().numerosAvecPrefixe(prefixe) + 1);
  }

  private byte[] lireIntact(ProcesVerbal pv) {
    byte[] contenu = d.stockage().lire(pv.getCheminFichier());
    if (!Empreintes.sha256(contenu).equals(pv.getEmpreinteSha256())) {
      throw new ConflitException(PV_ALTERE, "Le fichier du PV " + pv.getNumero() + " version "
          + pv.getVersion() + " ne correspond plus à son empreinte.");
    }
    return contenu;
  }

  private void verifierLecture(PorteeDeliberation portee) {
    Cible cible = cible(portee);
    if (!d.acces().estAutorise(PV_GENERER, cible)) {
      d.acces().verifier(DOSSIER_CONSULTER, cible);
    }
  }

  private ProcesVerbal trouver(Long pvId) {
    return d.pvs().findById(pvId)
        .orElseThrow(() -> new RessourceIntrouvableException("Procès-verbal", pvId));
  }

  private ProcesVerbalVue vue(ProcesVerbal pv) {
    return ProcesVerbalVue.de(pv, noms(Stream.of(pv.getGenerePar(), pv.getSignePar())));
  }

  private Map<Long, String> noms(Stream<Long> ids) {
    Map<Long, String> noms = new HashMap<>();
    d.comptes().comptes(ids.filter(Objects::nonNull).distinct().toList())
        .forEach((id, c) -> noms.put(id, c.nomComplet()));
    return noms;
  }

  private Optional<InfosEcole> ecole() {
    return ContexteEcole.ecoleCourante().flatMap(id -> d.ecoles().infos(id));
  }

  private static ZoneId zone(Optional<InfosEcole> ecole) {
    return ZoneId.of(ecole.map(InfosEcole::fuseauHoraire).orElse(FUSEAU_PAR_DEFAUT));
  }

  private static Cible cible(PorteeDeliberation portee) {
    return Cible.deliberation(null, portee.cycleId(), portee.niveauId(), portee.id());
  }

  private static Long utilisateurConnecte() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    try {
      return Long.valueOf(auth.getName());
    } catch (RuntimeException sansCompte) {
      throw new AccesRefuseException("Aucun utilisateur connecté.");
    }
  }

  /**
   * Logo de l'école en adresse {@code data:}, incorporé au PDF (décision 0034) : un document
   * généré garde le logo du moment ; nul sans logo (le sigle le remplace).
   */
  /** Cadre du logo en tête des documents : 14 mm de haut, 40 mm de large au plus (décision 0052). */
  private static final double LOGO_HAUTEUR_MM = 14;
  private static final double LOGO_LARGEUR_MAX_MM = 40;

  /**
   * Logo de l'école en tête du document ({@code logoEcole}, adresse {@code data:}) et sa taille
   * ({@code logoStyle}) : proportions gardées, quelle que soit sa forme (décision 0052).
   */
  private void mettreLogo(Map<String, Object> variables, Optional<InfosEcole> ecole) {
    Optional<Logo> logo = ecole.flatMap(e -> d.ecoles().logo(e.id()));
    variables.put("logoEcole", logo.map(Logo::adresseData).orElse(null));
    variables.put("logoStyle", logo.map(l -> {
      TailleLogo t = l.taille().dans(LOGO_LARGEUR_MAX_MM, LOGO_HAUTEUR_MM);
      return String.format(java.util.Locale.ROOT, "width: %.2fmm; height: %.2fmm;",
          t.largeur(), t.hauteur());
    }).orElse(null));
  }
}
