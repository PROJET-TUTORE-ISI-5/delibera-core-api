package com.delibera.portail.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.AccesRefuseException;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.erreur.RessourceIntrouvableException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.documents.service.FeuilleCodesAcces;
import com.delibera.documents.service.FichierDocument;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.portail.domaine.CompteEtudiant;
import com.delibera.portail.repository.CompteEtudiantRepository;
import com.delibera.portail.repository.InscriptionsPortailRepository;
import com.delibera.portail.service.AccesEtudiantVue.StatutAcces;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.securite.domaine.Cible;
import com.delibera.securite.service.ControleAccesService;
import com.delibera.securite.service.JetonsAleatoires;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccesEtudiantServiceImpl implements AccesEtudiantService {

  static final String PERMISSION = "ETUDIANT_ACCES_GERER";
  /** Validité d'un code d'activation (décision 0048). */
  static final Duration VALIDITE_CODE = Duration.ofDays(30);
  private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final CompteEtudiantRepository comptes;
  private final InscriptionsPortailRepository inscriptions;
  private final ControleAccesService acces;
  private final EcoleService ecoles;
  private final FeuilleCodesAcces feuille;
  private final AuditService audit;
  private final Clock horloge;

  @Autowired
  public AccesEtudiantServiceImpl(CompteEtudiantRepository comptes,
      InscriptionsPortailRepository inscriptions, ControleAccesService acces,
      EcoleService ecoles, FeuilleCodesAcces feuille, AuditService audit) {
    this(comptes, inscriptions, acces, ecoles, feuille, audit, Clock.systemUTC());
  }

  AccesEtudiantServiceImpl(CompteEtudiantRepository comptes,
      InscriptionsPortailRepository inscriptions, ControleAccesService acces,
      EcoleService ecoles, FeuilleCodesAcces feuille, AuditService audit, Clock horloge) {
    this.comptes = comptes;
    this.inscriptions = inscriptions;
    this.acces = acces;
    this.ecoles = ecoles;
    this.feuille = feuille;
    this.audit = audit;
    this.horloge = horloge;
  }

  @Override
  @Transactional(readOnly = true)
  public List<AccesEtudiantVue> lister(Long anneeId, Long niveauId) {
    List<InscriptionAnnuelle> population = populationAutorisee(anneeId, niveauId);
    Map<Long, CompteEtudiant> parEtudiant = comptesDe(population);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    return population.stream()
        .map(i -> vue(i.getEtudiant(), parEtudiant.get(i.getEtudiant().getId()), maintenant))
        .toList();
  }

  @Override
  public FichierDocument emettreCodes(Long anneeId, Long niveauId, boolean tous) {
    List<InscriptionAnnuelle> population = populationAutorisee(anneeId, niveauId);
    Map<Long, CompteEtudiant> parEtudiant = comptesDe(population);
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    LocalDateTime expireLe = maintenant.plus(VALIDITE_CODE);
    List<FeuilleCodesAcces.Ligne> lignes = new ArrayList<>();
    for (InscriptionAnnuelle i : population) {
      Etudiant e = i.getEtudiant();
      CompteEtudiant compte = parEtudiant.get(e.getId());
      StatutAcces statut = vue(e, compte, maintenant).statut();
      if (!tous && statut != StatutAcces.SANS_ACCES && statut != StatutAcces.CODE_EXPIRE) {
        continue;
      }
      String code = emettre(e, compte, expireLe, maintenant);
      lignes.add(new FeuilleCodesAcces.Ligne(e.getMatricule(), e.getNom(), e.getPrenom(), code));
    }
    if (lignes.isEmpty()) {
      throw new RegleMetierException("AUCUN_CODE_A_EMETTRE",
          "Tous les étudiants de ce niveau ont déjà un accès actif ou un code en attente.");
    }
    InscriptionAnnuelle premiere = population.getFirst();
    Niveau niveau = premiere.getNiveau();
    String annee = premiere.getAnneeAcademique().getCode();
    Long ecoleId = ecoleCourante();
    InfosEcole ecole = ecoles.infos(ecoleId)
        .orElseThrow(() -> new RessourceIntrouvableException("École", ecoleId));
    byte[] pdf = feuille.pdf(new FeuilleCodesAcces.Feuille(ecole.nom(), ecole.sigle(),
        ecoles.code(ecoleId).orElse(ecole.sigle()), annee, niveau.getCode(),
        jour(expireLe, ecole), lignes));
    audit.journaliser("CODES_ACCES_ETUDIANTS_EMIS", "Niveau", niveau.getId(), null,
        niveau.getCode() + " · " + annee + " : " + lignes.size() + " code(s)", null, null,
        Map.of("anneeId", anneeId, "nombre", lignes.size(), "tous", tous));
    return new FichierDocument("codes-acces-" + niveau.getCode() + "-" + annee + ".pdf",
        "application/pdf", pdf);
  }

  @Override
  public CodeAccesEmis emettreCode(Long etudiantId) {
    List<InscriptionAnnuelle> parcours = inscriptions.deLEtudiant(etudiantId);
    if (parcours.isEmpty()) {
      throw new RessourceIntrouvableException("Étudiant", etudiantId);
    }
    // A8 : le gestionnaire d'un des niveaux où l'étudiant a été inscrit
    if (parcours.stream().noneMatch(i -> acces.estAutorise(PERMISSION, cible(i.getNiveau())))) {
      acces.verifier(PERMISSION, cible(parcours.getFirst().getNiveau()));
      throw new AccesRefuseException("Vous ne gérez pas les accès de cet étudiant.");
    }
    Etudiant e = parcours.getFirst().getEtudiant();
    LocalDateTime maintenant = LocalDateTime.now(horloge);
    LocalDateTime expireLe = maintenant.plus(VALIDITE_CODE);
    String code = emettre(e, comptes.findByEtudiantId(e.getId()).orElse(null), expireLe,
        maintenant);
    audit.journaliser("CODE_ACCES_ETUDIANT_EMIS", "Etudiant", e.getId(), null,
        e.getMatricule() + " · " + e.getNomComplet(), null, null, null);
    return new CodeAccesEmis(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
        ecoles.code(ecoleCourante()).orElse(null), code, expireLe.toInstant(ZoneOffset.UTC));
  }

  private String emettre(Etudiant e, CompteEtudiant compte, LocalDateTime expireLe,
      LocalDateTime maintenant) {
    CompteEtudiant c = compte != null ? compte : new CompteEtudiant(e.getId());
    String code = CodesAcces.nouveau();
    c.emettreCode(JetonsAleatoires.empreinte(CodesAcces.normaliser(code)), expireLe,
        utilisateurCourant(), maintenant);
    comptes.save(c);
    return code;
  }

  private List<InscriptionAnnuelle> populationAutorisee(Long anneeId, Long niveauId) {
    List<InscriptionAnnuelle> population = inscriptions.population(anneeId, niveauId);
    if (population.isEmpty()) {
      throw new RessourceIntrouvableException("Inscriptions du niveau", niveauId);
    }
    acces.verifier(PERMISSION, cible(population.getFirst().getNiveau()));
    return population;
  }

  private Map<Long, CompteEtudiant> comptesDe(List<InscriptionAnnuelle> population) {
    return comptes.findByEtudiantIdIn(population.stream().map(i -> i.getEtudiant().getId())
            .toList()).stream()
        .collect(Collectors.toMap(CompteEtudiant::getEtudiantId, Function.identity()));
  }

  static AccesEtudiantVue vue(Etudiant e, CompteEtudiant c, LocalDateTime maintenant) {
    StatutAcces statut = c == null ? StatutAcces.SANS_ACCES
        : c.estActive() ? StatutAcces.ACTIF
        : c.aCodeEnAttente(maintenant) ? StatutAcces.CODE_EN_ATTENTE
        : StatutAcces.CODE_EXPIRE;
    Instant expire = c != null && c.aCodeEnAttente(maintenant)
        ? c.getCodeExpireLe().toInstant(ZoneOffset.UTC) : null;
    Instant connexion = c == null || c.getDerniereConnexion() == null ? null
        : c.getDerniereConnexion().toInstant(ZoneOffset.UTC);
    return new AccesEtudiantVue(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), statut,
        expire, connexion);
  }

  private static Cible cible(Niveau niveau) {
    return Cible.niveau(null, niveau.getCycle().getId(), niveau.getId());
  }

  private static String jour(LocalDateTime utc, InfosEcole ecole) {
    return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.of(ecole.fuseauHoraire()))
        .format(JOUR);
  }

  private static Long ecoleCourante() {
    return ContexteEcole.ecoleCourante().orElseThrow();
  }

  private static Long utilisateurCourant() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    try {
      return auth == null ? null : Long.valueOf(auth.getName());
    } catch (NumberFormatException e) {
      return null;
    }
  }
}
