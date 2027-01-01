package com.delibera.ecole.service;

import com.delibera.audit.service.AuditService;
import com.delibera.audit.service.StatistiquesAudit;
import com.delibera.commun.erreur.ConflitException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.deliberation.service.VolumesDeliberations;
import com.delibera.documents.service.VolumesDocuments;
import com.delibera.ecole.domaine.Ecole;
import com.delibera.ecole.domaine.StatutEcole;
import com.delibera.ecole.repository.EcoleRepository;
import com.delibera.ecole.service.VuesEcole.Administrateur;
import com.delibera.ecole.service.VuesEcole.Comptes;
import com.delibera.ecole.service.VuesEcole.EcoleVue;
import com.delibera.ecole.service.VuesEcole.FicheEcole;
import com.delibera.ecole.service.VuesEcole.Historique;
import com.delibera.ecole.service.VuesEcole.NouvelAdministrateur;
import com.delibera.ecole.service.VuesEcole.NouvelleEcole;
import com.delibera.ecole.service.VuesEcole.Utilisation;
import com.delibera.ecole.service.VuesEcole.UtilisationEcole;
import com.delibera.ecole.service.VuesEcole.UtilisationPlateforme;
import com.delibera.securite.service.ComptesEcoles;
import com.delibera.securite.service.ComptesEcoles.AdministrateurEcole;
import com.delibera.securite.service.ComptesEcoles.NombreComptes;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation de {@link GestionEcolesService} (CU15). Séparée de {@link EcoleServiceImpl}, que
 * M1 appelle à chaque requête : ce service appelle M1 à son tour, sans créer de cycle.
 */
@Service
@Transactional(readOnly = true)
class GestionEcolesServiceImpl implements GestionEcolesService {

  private static final String ENTITE = "Ecole";

  private final EcoleRepository ecoles;
  private final ComptesEcoles comptes;
  private final AuditService audit;
  private final StatistiquesAudit statistiques;
  private final LogosEcole logos;
  private final Volumes volumes;
  private final Clock horloge;

  /** Volumes de M7 et M8 pour la console : des nombres seulement (BNF13). */
  record Volumes(VolumesDeliberations deliberations, VolumesDocuments documents) {}

  @Autowired
  GestionEcolesServiceImpl(EcoleRepository ecoles, ComptesEcoles comptes, AuditService audit,
      StatistiquesAudit statistiques, LogosEcole logos, VolumesDeliberations deliberations,
      VolumesDocuments documents) {
    this(ecoles, comptes, audit, statistiques, logos, new Volumes(deliberations, documents),
        Clock.systemUTC());
  }

  GestionEcolesServiceImpl(EcoleRepository ecoles, ComptesEcoles comptes, AuditService audit,
      StatistiquesAudit statistiques, LogosEcole logos, Volumes volumes, Clock horloge) {
    this.ecoles = ecoles;
    this.comptes = comptes;
    this.audit = audit;
    this.statistiques = statistiques;
    this.logos = logos;
    this.volumes = volumes;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public EcoleVue changerLogo(Long ecoleId, byte[] contenu, String nomFichier) {
    Ecole ecole = ecole(ecoleId);
    logos.deposer(ecole, contenu, nomFichier, "logo, console de la plateforme");
    return vue(ecole, compter(ecole), true);
  }

  @Override
  @Transactional
  public EcoleVue retirerLogo(Long ecoleId) {
    Ecole ecole = ecole(ecoleId);
    logos.retirer(ecole, "logo, console de la plateforme");
    return vue(ecole, compter(ecole), false);
  }

  @Override
  public Logo logo(Long ecoleId) {
    Ecole ecole = ecole(ecoleId);
    return logos.lire(ecole.getId())
        .orElseThrow(() -> new RessourceIntrouvableException("Logo de l'école", ecoleId));
  }

  @Override
  @Transactional
  public EcoleVue creer(NouvelleEcole nouvelle, NouvelAdministrateur administrateur) {
    String code = CodesEcole.normaliser(nouvelle.code());
    CodesEcole.exigerUtilisable(code); // CODE_ECOLE_INVALIDE, CODE_ECOLE_RESERVE (décision 0053)
    if (ecoles.existsByCode(code)) {
      throw new ConflitException("CODE_ECOLE_DEJA_UTILISE",
          "Le code d'école " + code + " est déjà utilisé.");
    }
    comptes.exigerAdresseAdministrateur(administrateur.email());
    String fuseau = nouvelle.fuseauHoraire() == null || nouvelle.fuseauHoraire().isBlank()
        ? VuesEcole.FUSEAU_PAR_DEFAUT : nouvelle.fuseauHoraire();
    Ecole ecole = ecoles.saveAndFlush(new Ecole(code, nouvelle.nom(), nouvelle.sigle(), fuseau,
        nouvelle.doubleAuthentification(), aujourdhui(fuseau)));
    audit.journaliser("ECOLE_CREEE", ENTITE, ecole.getId(), null, ecole.getCode(), null, null,
        etat(ecole));
    comptes.creerAdministrateurInitial(ecole.getId(), administrateur.email(),
        administrateur.prenom(), administrateur.nom());
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  @Transactional
  public Administrateur inviterAdministrateur(Long ecoleId, NouvelAdministrateur nouvel) {
    Ecole ecole = ecole(ecoleId);
    AdministrateurEcole invite = comptes.inviterAdministrateur(ecole.getId(), nouvel.email(),
        nouvel.prenom(), nouvel.nom());
    audit.journaliser("ECOLE_ADMINISTRATEUR_INVITE", ENTITE, ecole.getId(), null,
        resume(invite), null, null, null);
    return administrateur(invite);
  }

  @Override
  @Transactional
  public Administrateur remplacerAdministrateur(Long ecoleId, Long utilisateurId,
      NouvelAdministrateur nouvel) {
    Ecole ecole = ecole(ecoleId);
    AdministrateurEcole remplacant = comptes.remplacerAdministrateur(ecole.getId(),
        utilisateurId, nouvel.email(), nouvel.prenom(), nouvel.nom());
    audit.journaliser("ECOLE_ADMINISTRATEUR_REMPLACE", ENTITE, ecole.getId(), null,
        resume(remplacant), null, null, null);
    return administrateur(remplacant);
  }

  @Override
  @Transactional
  public Administrateur renvoyerLienAdministrateur(Long ecoleId, Long utilisateurId) {
    Ecole ecole = ecole(ecoleId);
    AdministrateurEcole administrateur =
        comptes.renvoyerLienAdministrateur(ecole.getId(), utilisateurId);
    audit.journaliser("ECOLE_LIEN_ADMINISTRATEUR_RENVOYE", ENTITE, ecole.getId(), null,
        resume(administrateur), null, null, null);
    return administrateur(administrateur);
  }

  @Override
  public Page<EcoleVue> lister(Pageable page) {
    Pageable triee = page.getSort().isSorted() ? page
        : PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by("code"));
    Map<Long, NombreComptes> parEcole = comptes.comptesParEcole();
    Page<Ecole> trouvees = ecoles.findAll(triee);
    Set<Long> avecLogo = logos.ecolesAvecLogo(trouvees.map(Ecole::getId).toList());
    return trouvees.map(e -> vue(e,
        comptes(parEcole.getOrDefault(e.getId(), NombreComptes.AUCUN)),
        avecLogo.contains(e.getId())));
  }

  @Override
  public EcoleVue lire(Long ecoleId) {
    Ecole ecole = ecole(ecoleId);
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  @Transactional
  public EcoleVue modifier(Long ecoleId, String nom, String fuseauHoraire,
      Boolean doubleAuthentification) {
    Ecole ecole = ecole(ecoleId);
    Map<String, Object> avant = etat(ecole);
    ecole.modifier(nom == null ? ecole.getNom() : nom,
        fuseauHoraire == null ? ecole.getFuseauHoraire() : fuseauHoraire,
        doubleAuthentification == null ? ecole.isDoubleAuthentification()
            : doubleAuthentification);
    Map<String, Object> apres = etat(ecole);
    if (!avant.equals(apres)) {
      audit.journaliser("ECOLE_MODIFIEE", ENTITE, ecole.getId(), null, ecole.getCode(), null,
          avant, apres);
    }
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  @Transactional
  public EcoleVue corrigerCode(Long ecoleId, String nouveauCode) {
    Ecole ecole = ecole(ecoleId);
    if (CodesEcole.utilisableEnAdresse(ecole.getCode())) {
      throw new RegleMetierException("CODE_ECOLE_NON_MODIFIABLE",
          "Le code " + ecole.getCode() + " sert déjà d'adresse : il ne se modifie pas.");
    }
    String code = CodesEcole.normaliser(nouveauCode);
    CodesEcole.exigerUtilisable(code);
    if (ecoles.existsByCode(code)) {
      throw new ConflitException("CODE_ECOLE_DEJA_UTILISE",
          "Le code d'école " + code + " est déjà utilisé.");
    }
    String ancien = ecole.getCode();
    ecole.corrigerCode(code);
    ecoles.flush();
    audit.journaliser("ECOLE_MODIFIEE", ENTITE, ecole.getId(), null,
        code + " (code corrigé, ancien code " + ancien + ")", null, Map.of("code", ancien),
        Map.of("code", code));
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  @Transactional
  public EcoleVue suspendre(Long ecoleId, String motif) {
    Ecole ecole = ecole(ecoleId);
    boolean etaitActive = ecole.estActive();
    ecole.suspendre(motif); // MOTIF_OBLIGATOIRE, même pour une école déjà suspendue
    if (etaitActive) {
      int sessions = comptes.revoquerSessions(ecole.getId());
      audit.journaliser("ECOLE_SUSPENDUE", ENTITE, ecole.getId(), null,
          ecole.getCode() + " ; " + sessions + " session(s) fermée(s)", motif.strip(), null,
          null);
    }
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  @Transactional
  public EcoleVue reactiver(Long ecoleId) {
    Ecole ecole = ecole(ecoleId);
    if (!ecole.estActive()) {
      ecole.activer();
      audit.journaliser("ECOLE_REACTIVEE", ENTITE, ecole.getId(), null, ecole.getCode(), null,
          null, null);
    }
    return vue(ecole, compter(ecole), logos.existe(ecole.getId()));
  }

  @Override
  public FicheEcole fiche(Long ecoleId) {
    Ecole ecole = ecole(ecoleId);
    List<Administrateur> administrateurs = comptes.administrateurs(ecole.getId()).stream()
        .map(GestionEcolesServiceImpl::administrateur)
        .toList();
    Comptes nombres = compter(ecole);
    Utilisation utilisation = new Utilisation(nombres,
        statistiques.connexions(ecole.getId(), LocalDateTime.now(horloge).minusDays(30)),
        volumes.deliberations().parEcoleEtStatut().getOrDefault(ecole.getId(), Map.of()),
        volumes.documents().octetsParEcole().getOrDefault(ecole.getId(), 0L),
        VuesEcole.SOURCES_EN_ATTENTE);
    List<Historique> historique = statistiques.historique(ENTITE, ecole.getId(), "ECOLE_")
        .stream()
        .map(e -> new Historique(e.action(), e.date(), e.auteurId(), e.resume(), e.motif()))
        .toList();
    return new FicheEcole(vue(ecole, nombres, logos.existe(ecole.getId())),
        administrateurs.isEmpty() ? null : administrateurs.getFirst(), administrateurs,
        utilisation, historique);
  }

  @Override
  public UtilisationPlateforme utilisationPlateforme(int nombreDeMois) {
    if (nombreDeMois < 1 || nombreDeMois > 24) {
      throw new RegleMetierException("NOMBRE_DE_MOIS_INVALIDE",
          "Le nombre de mois va de 1 à 24.");
    }
    YearMonth courant = YearMonth.now(horloge);
    List<YearMonth> mois = new ArrayList<>();
    for (int i = nombreDeMois - 1; i >= 0; i--) {
      mois.add(courant.minusMonths(i));
    }
    Map<Long, Map<YearMonth, Long>> connexions = statistiques.connexionsParEcoleEtMois(
        mois.getFirst().atDay(1).atStartOfDay());
    Map<Long, NombreComptes> parEcole = comptes.comptesParEcole();
    Map<Long, Map<String, Long>> deliberations = volumes.deliberations().parEcoleEtStatut();
    Map<StatutEcole, Long> parStatut = new EnumMap<>(StatutEcole.class);
    for (StatutEcole statut : StatutEcole.values()) {
      parStatut.put(statut, ecoles.countByStatut(statut));
    }
    List<UtilisationEcole> lignes = ecoles.findAll(Sort.by("code")).stream()
        .map(e -> new UtilisationEcole(e.getId(), e.getCode(), e.getNom(), e.getStatut(),
            comptes(parEcole.getOrDefault(e.getId(), NombreComptes.AUCUN)),
            VolumesDeliberations.enCours(deliberations.getOrDefault(e.getId(), Map.of())),
            mois.stream()
                .map(m -> connexions.getOrDefault(e.getId(), Map.of()).getOrDefault(m, 0L))
                .toList()))
        .toList();
    return new UtilisationPlateforme(parStatut, mois, lignes, VuesEcole.SOURCES_EN_ATTENTE);
  }

  private Ecole ecole(Long ecoleId) {
    return ecoles.findById(ecoleId)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
  }

  /** Jour courant dans le fuseau de l'école ; un fuseau inconnu sera refusé par l'école. */
  private LocalDate aujourdhui(String fuseau) {
    try {
      return LocalDate.now(horloge.withZone(ZoneId.of(fuseau.strip())));
    } catch (DateTimeException e) {
      return LocalDate.now(horloge);
    }
  }

  private static Administrateur administrateur(AdministrateurEcole a) {
    return new Administrateur(a.id(), a.prenom(), a.nom(), a.email(), a.statut().name(),
        a.derniereConnexion(), a.applicationEnregistree(), a.enAttente());
  }

  /** Compte et état, sans l'adresse : l'historique de la fiche reste fait de volumes. */
  private static String resume(AdministrateurEcole a) {
    return "Compte " + a.id() + " ; " + a.statut().name();
  }

  private Comptes compter(Ecole ecole) {
    return comptes(comptes.comptes(ecole.getId()));
  }

  private static Comptes comptes(NombreComptes n) {
    return new Comptes(n.actifs(), n.enAttenteActivation(), n.desactives(), n.total());
  }

  static EcoleVue vue(Ecole e, Comptes comptes, boolean logo) {
    return new EcoleVue(e.getId(), e.getCode(), e.getNom(), e.getSigle(), e.getStatut(),
        e.getDateAdhesion(), e.getFuseauHoraire(), e.isDoubleAuthentification(), comptes, logo);
  }

  private static Map<String, Object> etat(Ecole e) {
    Map<String, Object> etat = new LinkedHashMap<>();
    etat.put("code", e.getCode());
    etat.put("nom", e.getNom());
    etat.put("sigle", e.getSigle());
    etat.put("fuseauHoraire", e.getFuseauHoraire());
    etat.put("doubleAuthentification", e.isDoubleAuthentification());
    return etat;
  }
}
