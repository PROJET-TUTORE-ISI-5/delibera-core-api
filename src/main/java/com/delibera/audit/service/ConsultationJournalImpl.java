package com.delibera.audit.service;

import com.delibera.audit.domaine.JournalAudit;
import com.delibera.audit.repository.CriteresJournal;
import com.delibera.audit.repository.JournalAuditRepository;
import com.delibera.audit.service.VuesAudit.ActionVue;
import com.delibera.audit.service.VuesAudit.DetailEntreeAudit;
import com.delibera.audit.service.VuesAudit.EntreeAudit;
import com.delibera.audit.service.VuesAudit.FichierExport;
import com.delibera.audit.service.VuesAudit.FiltreAudit;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.service.AnnuaireUtilisateurs;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Implémentation de {@link ConsultationJournal}. */
@Service
@Transactional(readOnly = true)
class ConsultationJournalImpl implements ConsultationJournal {

  static final int TAILLE_PAGE = 50;
  static final int HISTORIQUE_MAX = 50;
  static final String PERIODE_INVALIDE = "PERIODE_INVALIDE";
  static final String JOURNAL_EXPORTE = "JOURNAL_EXPORTE";
  static final String SANS_ECOLE = "PLATEFORME";

  private final JournalAuditRepository journal;
  private final AnnuaireUtilisateurs annuaire;
  private final EcoleService ecoles;
  private final AuditService audit;
  private final JsonMapper json;
  private final ZoneId fuseauPlateforme;
  private final Clock horloge;

  @Autowired
  ConsultationJournalImpl(JournalAuditRepository journal, AnnuaireUtilisateurs annuaire,
      EcoleService ecoles, AuditService audit, JsonMapper json,
      @Value("${delibera.securite.fuseau-horaire-plateforme:Africa/Douala}")
          String fuseauPlateforme) {
    this(journal, annuaire, ecoles, audit, json, ZoneId.of(fuseauPlateforme), Clock.systemUTC());
  }

  ConsultationJournalImpl(JournalAuditRepository journal, AnnuaireUtilisateurs annuaire,
      EcoleService ecoles, AuditService audit, JsonMapper json, ZoneId fuseauPlateforme,
      Clock horloge) {
    this.journal = journal;
    this.annuaire = annuaire;
    this.ecoles = ecoles;
    this.audit = audit;
    this.json = json;
    this.fuseauPlateforme = fuseauPlateforme;
    this.horloge = horloge;
  }

  @Override
  public Page<EntreeAudit> rechercher(FiltreAudit filtre, int page) {
    Long ecoleId = ecoleCourante();
    Page<JournalAudit> entrees = journal.rechercher(criteres(filtre, ecoleId, zone(ecoleId)),
        PageRequest.of(Math.max(page, 0), TAILLE_PAGE));
    Map<Long, String> noms = noms(entrees.getContent());
    return entrees.map(e -> vue(e, noms));
  }

  @Override
  public DetailEntreeAudit lire(Long entreeId) {
    Long ecoleId = ecoleCourante();
    JournalAudit entree = journal.findById(entreeId)
        .filter(e -> Objects.equals(e.getEcoleId(), ecoleId))
        .orElseThrow(() -> new RessourceIntrouvableException("Entrée du journal", entreeId));
    List<JournalAudit> historique = entree.getEntite() == null || entree.getEntiteId() == null
        ? List.of()
        : journal.rechercher(CriteresJournal.objet(ecoleId, entree.getEntite(),
            entree.getEntiteId()), PageRequest.of(0, HISTORIQUE_MAX)).getContent();
    Map<Long, String> noms = noms(concat(entree, historique));
    return new DetailEntreeAudit(vue(entree, noms), lireJson(entree.getAncienneValeur()),
        lireJson(entree.getNouvelleValeur()),
        historique.stream().map(e -> vue(e, noms)).toList());
  }

  @Override
  public List<ActionVue> actions() {
    return CatalogueActions.toutes();
  }

  @Override
  @Transactional
  public FichierExport exporter(FiltreAudit filtre) {
    Long ecoleId = ecoleCourante();
    Optional<InfosEcole> ecole = ecoleId == null ? Optional.empty() : ecoles.infos(ecoleId);
    ZoneId zone = zone(ecole);
    List<JournalAudit> entrees = journal.toutes(criteres(filtre, ecoleId, zone));
    byte[] contenu = ClasseurJournal.ecrire(entrees, noms(entrees), zone);

    Map<String, Object> trace = new LinkedHashMap<>();
    trace.put("filtres", filtre);
    trace.put("lignes", entrees.size());
    audit.journaliser(JOURNAL_EXPORTE, null, null, null,
        entrees.size() + " entrée(s) exportée(s)", null, null, trace);

    String nom = "journal-audit-" + ecole.map(InfosEcole::sigle).orElse(SANS_ECOLE) + "-"
        + (filtre.du() == null ? "origine" : filtre.du()) + "_"
        + (filtre.au() == null ? LocalDate.now(horloge.withZone(zone)) : filtre.au()) + ".xlsx";
    return new FichierExport(nom, contenu);
  }

  /** École de l'utilisateur ; {@code null} pour un compte de la plateforme. */
  private static Long ecoleCourante() {
    return ContexteEcole.ecoleCourante().orElse(null);
  }

  private ZoneId zone(Long ecoleId) {
    return zone(ecoleId == null ? Optional.empty() : ecoles.infos(ecoleId));
  }

  private ZoneId zone(Optional<InfosEcole> ecole) {
    return ecole.map(e -> ZoneId.of(e.fuseauHoraire())).orElse(fuseauPlateforme);
  }

  /** Jours du fuseau de l'école convertis en instants UTC ; {@code au} est compris. */
  private static CriteresJournal criteres(FiltreAudit f, Long ecoleId, ZoneId zone) {
    if (f.du() != null && f.au() != null && f.du().isAfter(f.au())) {
      throw new RegleMetierException(PERIODE_INVALIDE,
          "Le premier jour de la période suit le dernier.");
    }
    return new CriteresJournal(ecoleId, debutDuJour(f.du(), zone),
        f.au() == null ? null : debutDuJour(f.au().plusDays(1), zone), f.utilisateurId(),
        vide(f.action()), vide(f.entite()), f.entiteId(), f.deliberationId(), vide(f.texte()),
        actionsParmi(f.categorie()), actionsHors(f.categorie()));
  }

  /** Codes admis pour une catégorie du catalogue ; rien pour AUTRE ou sans catégorie. */
  static List<String> actionsParmi(CategorieAction categorie) {
    return categorie == null || categorie == CategorieAction.AUTRE
        ? null
        : CatalogueActions.codes(categorie);
  }

  /** AUTRE : tout code qui n'est pas dans l'une des trois autres catégories. */
  static List<String> actionsHors(CategorieAction categorie) {
    if (categorie != CategorieAction.AUTRE) {
      return null;
    }
    return Stream.of(CategorieAction.SECURITE, CategorieAction.NOTE,
        CategorieAction.DELIBERATION).flatMap(c -> CatalogueActions.codes(c).stream()).toList();
  }

  private static LocalDateTime debutDuJour(LocalDate jour, ZoneId zone) {
    return jour == null
        ? null
        : jour.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
  }

  private static String vide(String valeur) {
    return valeur == null || valeur.isBlank() ? null : valeur.strip();
  }

  private Map<Long, String> noms(Collection<JournalAudit> entrees) {
    return annuaire.nomsComplets(entrees.stream().map(JournalAudit::getUtilisateurId)
        .filter(Objects::nonNull).distinct().toList());
  }

  private static List<JournalAudit> concat(JournalAudit entree, List<JournalAudit> autres) {
    List<JournalAudit> toutes = new ArrayList<>(autres);
    toutes.add(entree);
    return toutes;
  }

  private static EntreeAudit vue(JournalAudit e, Map<Long, String> noms) {
    ActionVue action = CatalogueActions.decrire(e.getAction());
    return new EntreeAudit(e.getId(), e.getDateAction().toInstant(ZoneOffset.UTC),
        e.getUtilisateurId(), auteur(noms, e.getUtilisateurId()), e.getAdresseIp(), e.getAction(),
        action.libelle(), action.categorie(), e.getEntite(), e.getEntiteId(),
        e.getDeliberationId(), e.getResume(), e.getMotif());
  }

  /** Nom de l'auteur ; aucun pour une entrée sans auteur identifié. */
  static String auteur(Map<Long, String> noms, Long utilisateurId) {
    return utilisateurId == null ? null : noms.get(utilisateurId);
  }

  /** Valeur enregistrée en JSON ; une valeur illisible est rendue comme texte. */
  private JsonNode lireJson(String valeur) {
    if (valeur == null) {
      return null;
    }
    try {
      return json.readTree(valeur);
    } catch (JacksonException e) {
      return json.valueToTree(valeur);
    }
  }
}
