package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.config.SecuriteProprietes;
import com.delibera.securite.domaine.CanalSession;
import com.delibera.securite.domaine.EtapeConnexion;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation de {@link AuthService} (CU00, décisions 0001 et 0004).
 *
 * <p>Les refus ({@link EchecAuthentificationException}) n'annulent pas la transaction : l'échec
 * compté, le verrouillage, la révocation et leur journal sont enregistrés avec la réponse
 * d'erreur.
 *
 * <p>Aucune réponse ne révèle l'existence ou l'état d'un compte avant la vérification du mot de
 * passe : adresse inconnue, compte non activé et compte verrouillé reçoivent la réponse neutre,
 * après un calcul BCrypt factice pour que le temps de réponse ne les distingue pas.
 */
@Service
@Transactional(noRollbackFor = EchecAuthentificationException.class)
class AuthServiceImpl implements AuthService {

  private static final String ENTITE = "Utilisateur";
  private static final String EMETTEUR_TOTP = "Délibéra";
  /** Validité du code envoyé par e-mail (décision 0038). */
  static final Duration VALIDITE_CODE_EMAIL = Duration.ofMinutes(5);
  /** Délai avant de pouvoir demander un nouveau code par e-mail (décision 0038). */
  static final Duration DELAI_RENVOI_CODE = Duration.ofSeconds(45);

  private final UtilisateurRepository utilisateurs;
  private final JetonUtilisateurRepository jetons;
  private final SessionUtilisateurRepository sessions;
  private final EcoleService ecoles;
  private final PasswordEncoder encodeur;
  private final PolitiqueMotDePasse politique;
  private final ChiffrementAes chiffrement;
  private final EmetteurJetonAcces emetteur;
  private final AuditService audit;
  private final NotificationService notifications;
  private final EmissionLienActivation liensActivation;
  private final SecuriteProprietes proprietes;
  private final Clock horloge;
  private final String empreinteFactice;
  private final CompteurEchecs echecs;

  @Autowired
  AuthServiceImpl(UtilisateurRepository utilisateurs, JetonUtilisateurRepository jetons,
      SessionUtilisateurRepository sessions, EcoleService ecoles, PasswordEncoder encodeur,
      PolitiqueMotDePasse politique, ChiffrementAes chiffrement, EmetteurJetonAcces emetteur,
      AuditService audit, NotificationService notifications,
      EmissionLienActivation liensActivation, SecuriteProprietes proprietes) {
    this(utilisateurs, jetons, sessions, ecoles, encodeur, politique, chiffrement, emetteur, audit,
        notifications, liensActivation, proprietes, Clock.systemUTC());
  }

  AuthServiceImpl(UtilisateurRepository utilisateurs, JetonUtilisateurRepository jetons,
      SessionUtilisateurRepository sessions, EcoleService ecoles, PasswordEncoder encodeur,
      PolitiqueMotDePasse politique, ChiffrementAes chiffrement, EmetteurJetonAcces emetteur,
      AuditService audit, NotificationService notifications,
      EmissionLienActivation liensActivation, SecuriteProprietes proprietes, Clock horloge) {
    this.utilisateurs = utilisateurs;
    this.jetons = jetons;
    this.sessions = sessions;
    this.ecoles = ecoles;
    this.encodeur = encodeur;
    this.politique = politique;
    this.chiffrement = chiffrement;
    this.emetteur = emetteur;
    this.audit = audit;
    this.notifications = notifications;
    this.liensActivation = liensActivation;
    this.proprietes = proprietes;
    this.horloge = horloge;
    this.empreinteFactice = encodeur.encode("mot-de-passe-factice-delibera");
    this.echecs = new CompteurEchecs(jetons, ecoles, audit, notifications, proprietes);
  }

  // --- Première étape : e-mail et mot de passe ---

  @Override
  public ResultatConnexion connecter(String email, String motDePasse, String adresseIp,
      CanalSession canal) {
    LocalDateTime maintenant = maintenant();
    String mdp = motDePasse == null ? "" : motDePasse;
    Optional<Utilisateur> compte = trouverParEmail(email);
    if (compte.isEmpty()) {
      encodeur.matches(mdp, empreinteFactice);
      journaliserSansAuteur(null, "CONNEXION_ECHOUEE", "Adresse inconnue");
      throw EchecAuthentificationException.identifiantsInvalides();
    }
    Utilisateur utilisateur = compte.get();
    if (utilisateur.estEnAttenteActivation() || utilisateur.estVerrouille(maintenant)) {
      // Pendant un verrouillage, le mot de passe n'est pas vérifié, même juste.
      encodeur.matches(mdp, empreinteFactice);
      journaliserSansAuteur(utilisateur, "CONNEXION_ECHOUEE", utilisateur.estEnAttenteActivation()
          ? "Compte non activé" : "Compte verrouillé");
      throw EchecAuthentificationException.identifiantsInvalides();
    }
    if (!encodeur.matches(mdp, utilisateur.getMotDePasseHache())) {
      journaliserSansAuteur(utilisateur, "CONNEXION_ECHOUEE", "Mot de passe incorrect");
      compterEchec(utilisateur, maintenant);
      throw EchecAuthentificationException.identifiantsInvalides();
    }
    verifierAcces(utilisateur);
    EtapeConnexion etape = etapeSuivante(utilisateur, null);
    if (!estEtapeCode(etape)) {
      // Avec un second facteur, seul un code valide remet le compteur à zéro.
      utilisateur.reinitialiserEchecs();
    }
    return poursuivre(utilisateur, etape, adresseIp, canal);
  }

  // --- Activation (CU12, amorçage) ---

  @Override
  public ResultatConnexion activer(String jetonActivation, String motDePasse) {
    if (jetonActivation == null || jetonActivation.isBlank()) {
      throw EchecAuthentificationException.lienInvalide();
    }
    LocalDateTime maintenant = maintenant();
    JetonUtilisateur jeton = jetons
        .findByEmpreinteAndType(JetonsAleatoires.empreinte(jetonActivation), TypeJeton.ACTIVATION)
        .filter(j -> j.estValide(maintenant))
        .orElseThrow(EchecAuthentificationException::lienInvalide);
    Utilisateur utilisateur = jeton.getUtilisateur();
    if (!utilisateur.estEnAttenteActivation()) {
      jeton.revoquer();
      throw EchecAuthentificationException.lienInvalide();
    }
    verifierAcces(utilisateur);
    politique.exigerConforme(motDePasse, utilisateur);
    utilisateur.changerMotDePasse(encodeur.encode(motDePasse), maintenant);
    jeton.consommer();
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(), TypeJeton.ACTIVATION)
        .forEach(JetonUtilisateur::revoquer);
    journaliser(utilisateur, "COMPTE_ACTIVE", null);
    // Le mot de passe vient d'être choisi : le parcours reprend après le changement imposé.
    return poursuivre(utilisateur,
        etapeSuivante(utilisateur, EtapeConnexion.CHANGEMENT_MOT_DE_PASSE),
        ContexteRequete.adresseIp(), CanalSession.WEB);
  }

  // --- Mot de passe oublié (CU18) ---

  @Override
  public void demanderReinitialisation(String email) {
    Optional<Utilisateur> compte = trouverParEmail(email);
    if (compte.isEmpty() || !accesOuvert(compte.get())) {
      // Adresse inconnue, compte désactivé ou école suspendue : rien ne part, même réponse.
      return;
    }
    Utilisateur utilisateur = compte.get();
    if (utilisateur.estEnAttenteActivation()) {
      liensActivation.emettre(utilisateur);
      return;
    }
    LocalDateTime maintenant = maintenant();
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
        TypeJeton.REINITIALISATION).forEach(JetonUtilisateur::revoquer);
    String jeton = JetonsAleatoires.nouveau();
    LocalDateTime expireLe = maintenant.plus(TypeJeton.REINITIALISATION.validiteParDefaut());
    jetons.save(new JetonUtilisateur(utilisateur, TypeJeton.REINITIALISATION,
        JetonsAleatoires.empreinte(jeton), expireLe));
    envoyerCourrielReinitialisation(utilisateur, jeton, maintenant, expireLe);
  }

  @Override
  @Transactional(readOnly = true)
  public String adresseDuLienDeReinitialisation(String jetonReinitialisation) {
    Utilisateur utilisateur = jetonReinitialisation(jetonReinitialisation, maintenant())
        .getUtilisateur();
    if (utilisateur.estEnAttenteActivation()) {
      throw EchecAuthentificationException.lienInvalide();
    }
    verifierAcces(utilisateur);
    return utilisateur.getEmail();
  }

  @Override
  public void reinitialiser(String jetonReinitialisation, String nouveauMotDePasse) {
    LocalDateTime maintenant = maintenant();
    JetonUtilisateur jeton = jetonReinitialisation(jetonReinitialisation, maintenant);
    Utilisateur utilisateur = jeton.getUtilisateur();
    if (utilisateur.estEnAttenteActivation()) {
      jeton.revoquer();
      throw EchecAuthentificationException.lienInvalide();
    }
    verifierAcces(utilisateur);
    politique.exigerConforme(nouveauMotDePasse, utilisateur);
    // Le verrouillage en cours n'est pas levé (CU18) : seul l'administrateur peut le lever.
    utilisateur.changerMotDePasse(encodeur.encode(nouveauMotDePasse), maintenant);
    jeton.consommer();
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
        TypeJeton.REINITIALISATION).forEach(JetonUtilisateur::revoquer);
    revoquerJetonsEtape(utilisateur);
    sessions.findByUtilisateurIdAndRevoqueeFalseOrderByDerniereActiviteDesc(utilisateur.getId())
        .forEach(SessionUtilisateur::revoquer);
    journaliser(utilisateur, "MOT_DE_PASSE_REINITIALISE", "Sessions ouvertes révoquées");
  }

  /** Jeton de réinitialisation valable (ni expiré, ni utilisé, ni remplacé), sinon LIEN_INVALIDE. */
  private JetonUtilisateur jetonReinitialisation(String jeton, LocalDateTime maintenant) {
    if (jeton == null || jeton.isBlank()) {
      throw EchecAuthentificationException.lienInvalide();
    }
    return jetons
        .findByEmpreinteAndType(JetonsAleatoires.empreinte(jeton), TypeJeton.REINITIALISATION)
        .filter(j -> j.estValide(maintenant))
        .orElseThrow(EchecAuthentificationException::lienInvalide);
  }

  // --- Étapes intermédiaires ---

  @Override
  public ResultatConnexion verifierCode(String jetonEtape, String codeTotp,
      CanalSession canal) {
    JetonUtilisateur jeton = jetonEtape(jetonEtape, EtapeConnexion.CODE_TOTP,
        EtapeConnexion.CODE_EMAIL);
    Utilisateur utilisateur = jeton.getUtilisateur();
    boolean valide = jeton.getEtape() == EtapeConnexion.CODE_EMAIL
        ? codeEmailValide(jeton, codeTotp)
        : Totp.verifier(chiffrement.dechiffrer(utilisateur.getSecretTotpChiffre()), codeTotp,
            horloge.instant());
    if (!valide) {
      throw refuserCode(utilisateur, jeton.getEtape());
    }
    utilisateur.reinitialiserEchecs();
    jeton.consommer();
    // Les deux étapes de code sont exclusives : la suite vient après la dernière des deux.
    return poursuivre(utilisateur, etapeSuivante(utilisateur, EtapeConnexion.CODE_EMAIL),
        ContexteRequete.adresseIp(), canal);
  }

  @Override
  public ResultatConnexion renvoyerCode(String jetonEtape) {
    JetonUtilisateur jeton = jetonEtape(jetonEtape, EtapeConnexion.CODE_EMAIL);
    Duration ecoule = Duration.between(jeton.getCodeEnvoyeLe(), maintenant());
    if (ecoule.compareTo(DELAI_RENVOI_CODE) < 0) {
      long restant = DELAI_RENVOI_CODE.minus(ecoule).toMillis();
      throw EchecAuthentificationException.renvoiTropTot((restant + 999) / 1000);
    }
    // Nouveau jeton et nouveau code : l'ancien code ne vaut plus rien.
    return emettreJetonEtape(jeton.getUtilisateur(), EtapeConnexion.CODE_EMAIL);
  }

  /** Comparaison à temps constant de l'empreinte du code saisi avec celle du code envoyé. */
  private static boolean codeEmailValide(JetonUtilisateur jeton, String code) {
    if (code == null || !code.matches("\\d{6}")) {
      return false;
    }
    return MessageDigest.isEqual(
        empreinteCode(jeton.getEmpreinte(), code).getBytes(StandardCharsets.UTF_8),
        jeton.getEmpreinteCode().getBytes(StandardCharsets.UTF_8));
  }

  /** Empreinte du code, salée par celle du jeton : deux comptes n'ont jamais la même. */
  private static String empreinteCode(String empreinteJeton, String code) {
    return JetonsAleatoires.empreinte(empreinteJeton + ":" + code);
  }

  private static boolean estEtapeCode(EtapeConnexion etape) {
    return etape == EtapeConnexion.CODE_TOTP || etape == EtapeConnexion.CODE_EMAIL;
  }

  @Override
  public ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse,
      CanalSession canal) {
    JetonUtilisateur jeton = jetonEtape(jetonEtape, EtapeConnexion.CHANGEMENT_MOT_DE_PASSE);
    Utilisateur utilisateur = jeton.getUtilisateur();
    politique.exigerConforme(nouveauMotDePasse, utilisateur);
    utilisateur.changerMotDePasse(encodeur.encode(nouveauMotDePasse), maintenant());
    journaliser(utilisateur, "MOT_DE_PASSE_CHANGE", "Changement imposé à la connexion");
    jeton.consommer();
    return poursuivre(utilisateur,
        etapeSuivante(utilisateur, EtapeConnexion.CHANGEMENT_MOT_DE_PASSE),
        ContexteRequete.adresseIp(), canal);
  }

  @Override
  public EnrolementTotp demarrerEnrolement(String jetonEtape) {
    Utilisateur utilisateur =
        jetonEtape(jetonEtape, EtapeConnexion.ENROLEMENT_TOTP).getUtilisateur();
    String secret = Totp.nouveauSecret();
    utilisateur.preparerSecretTotp(chiffrement.chiffrer(secret));
    return new EnrolementTotp(secret, Totp.uri(emetteurTotp(utilisateur),
        utilisateur.getEmail(), secret));
  }

  @Override
  public ResultatConnexion confirmerEnrolement(String jetonEtape, String codeTotp,
      CanalSession canal) {
    JetonUtilisateur jeton = jetonEtape(jetonEtape, EtapeConnexion.ENROLEMENT_TOTP);
    Utilisateur utilisateur = jeton.getUtilisateur();
    if (utilisateur.getSecretTotpEnAttenteChiffre() == null) {
      throw EchecAuthentificationException.enrolementNonDemarre();
    }
    String secret = chiffrement.dechiffrer(utilisateur.getSecretTotpEnAttenteChiffre());
    if (!Totp.verifier(secret, codeTotp, horloge.instant())) {
      throw refuserCode(utilisateur);
    }
    utilisateur.confirmerSecretTotp(maintenant());
    utilisateur.reinitialiserEchecs();
    journaliser(utilisateur, "APPLICATION_AUTHENTIFICATION_ENREGISTREE", null);
    jeton.consommer();
    return poursuivre(utilisateur, etapeSuivante(utilisateur, EtapeConnexion.ENROLEMENT_TOTP),
        ContexteRequete.adresseIp(), canal);
  }

  // --- Renouvellement et déconnexion ---

  @Override
  public JetonsSession renouveler(String jetonRenouvellement) {
    if (jetonRenouvellement == null || jetonRenouvellement.isBlank()) {
      throw EchecAuthentificationException.sessionExpiree();
    }
    LocalDateTime maintenant = maintenant();
    String empreinte = JetonsAleatoires.empreinte(jetonRenouvellement);
    Optional<SessionUtilisateur> courante =
        sessions.findByEmpreinteJetonRenouvellement(empreinte);
    if (courante.isEmpty()) {
      throw refuserJetonPrecedent(empreinte, maintenant);
    }
    SessionUtilisateur session = courante.get();
    if (session.isRevoquee()) {
      throw EchecAuthentificationException.sessionRevoquee();
    }
    if (!session.estActive(maintenant, proprietes.inactiviteMax(), proprietes.dureeMaxSession())) {
      throw EchecAuthentificationException.sessionExpiree();
    }
    Utilisateur utilisateur = session.getUtilisateur();
    Long ecole = session.getEcoleId();
    if (!accesOuvert(utilisateur) || ecole != null
        && (!utilisateur.peutTravaillerDans(ecole) || !ecoles.estActive(ecole))) {
      session.revoquer();
      throw EchecAuthentificationException.sessionRevoquee();
    }
    verifierAdresseConsole(utilisateur, session.getCanal());
    String nouveau = JetonsAleatoires.nouveau();
    session.renouveler(JetonsAleatoires.empreinte(nouveau), maintenant);
    return jetonsSession(utilisateur, session, nouveau);
  }

  @Override
  public void deconnecter(Long sessionId) {
    if (sessionId != null) {
      sessions.findById(sessionId).ifPresent(this::fermer);
    }
  }

  @Override
  public void deconnecterParJeton(String jetonRenouvellement) {
    if (jetonRenouvellement != null && !jetonRenouvellement.isBlank()) {
      sessions.findByEmpreinteJetonRenouvellement(JetonsAleatoires.empreinte(jetonRenouvellement))
          .ifPresent(this::fermer);
    }
  }

  private void fermer(SessionUtilisateur session) {
    if (!session.isRevoquee()) {
      session.revoquer();
      journaliser(session.getUtilisateur(), "DECONNEXION", null);
    }
  }

  /**
   * Jeton inconnu comme jeton courant : c'est peut-être le précédent d'une session. Dans le délai,
   * deux onglets ont renouvelé en même temps ; au-delà, c'est un réemploi, et la session est
   * révoquée (décision 0004).
   */
  private EchecAuthentificationException refuserJetonPrecedent(String empreinte,
      LocalDateTime maintenant) {
    Optional<SessionUtilisateur> precedente = sessions.findByEmpreinteJetonPrecedent(empreinte);
    if (precedente.isEmpty()) {
      return EchecAuthentificationException.sessionExpiree();
    }
    SessionUtilisateur session = precedente.get();
    if (session.isRevoquee()) {
      return EchecAuthentificationException.sessionRevoquee();
    }
    if (session.estReemploiTardif(empreinte, maintenant,
        proprietes.delaiRenouvellementConcurrent())) {
      session.revoquer();
      journaliserSansAuteur(session.getUtilisateur(), "REEMPLOI_JETON_RENOUVELLEMENT",
          "Session révoquée : jeton de renouvellement déjà remplacé présenté de nouveau · "
              + detailCanal(session.getCanal()));
      return EchecAuthentificationException.sessionRevoquee();
    }
    return EchecAuthentificationException.renouvellementConcurrent();
  }

  // --- Parcours ---

  /**
   * Première étape applicable après {@code apres}, dans l'ordre {@code CODE_TOTP} ou
   * {@code CODE_EMAIL}, {@code CHANGEMENT_MOT_DE_PASSE}, {@code ENROLEMENT_TOTP} ; nulle si la
   * session peut s'ouvrir. Une étape franchie n'est jamais redemandée dans le même parcours.
   *
   * <p>Second facteur (décision 0038) : le code de l'application si le compte en a une, sinon un
   * code par e-mail, quel que soit le réglage de l'école. Ce réglage oblige seulement à
   * enregistrer une application ; l'administrateur de la plateforme n'y est pas soumis.
   */
  EtapeConnexion etapeSuivante(Utilisateur utilisateur, EtapeConnexion apres) {
    // Exigée si l'une des écoles accessibles l'exige : changer d'école ne redemande rien (0044)
    boolean exigee = !utilisateur.estAdministrateurPlateforme()
        && ecolesAccessibles(utilisateur).stream()
            .anyMatch(e -> ecoles.infos(e).map(InfosEcole::doubleAuthentification).orElse(false));
    for (EtapeConnexion etape : EtapeConnexion.values()) {
      if (apres != null && etape.ordinal() <= apres.ordinal()) {
        continue;
      }
      boolean requise = switch (etape) {
        case CODE_TOTP -> utilisateur.aSecretTotp();
        case CODE_EMAIL -> !utilisateur.aSecretTotp();
        case CHANGEMENT_MOT_DE_PASSE -> utilisateur.isDoitChangerMotDePasse();
        case ENROLEMENT_TOTP -> exigee && !utilisateur.aSecretTotp();
      };
      if (requise) {
        return etape;
      }
    }
    return null;
  }

  private ResultatConnexion poursuivre(Utilisateur utilisateur, EtapeConnexion etape,
      String adresseIp, CanalSession canal) {
    verifierAdresseConsole(utilisateur, canal);
    return etape == null ? ouvrirSession(utilisateur, adresseIp, canal)
        : emettreJetonEtape(utilisateur, etape);
  }

  /**
   * Décision 0054 : avec une console configurée, un compte de la plateforme n'ouvre ou ne renouvelle
   * de session web que depuis elle (en-tête {@code Origin}), et elle n'en ouvre que pour eux. Le
   * mobile n'est pas concerné. Vérifié après le mot de passe : le refus ne renseigne pas un tiers.
   */
  private void verifierAdresseConsole(Utilisateur utilisateur, CanalSession canal) {
    String console = LiensClient.origineConsole(proprietes);
    if (console.isEmpty() || canal != CanalSession.WEB) {
      return;
    }
    boolean depuisConsole = console.equalsIgnoreCase(ContexteRequete.origine());
    if (utilisateur.estAdministrateurPlateforme() && !depuisConsole) {
      journaliserSansAuteur(utilisateur, "CONNEXION_ECHOUEE", "Hors de la console");
      throw EchecAuthentificationException.consoleRequise();
    }
    if (!utilisateur.estAdministrateurPlateforme() && depuisConsole) {
      journaliserSansAuteur(utilisateur, "CONNEXION_ECHOUEE", "Console réservée à la plateforme");
      throw EchecAuthentificationException.consoleReservee();
    }
  }

  private ResultatConnexion emettreJetonEtape(Utilisateur utilisateur, EtapeConnexion etape) {
    revoquerJetonsEtape(utilisateur);
    String jeton = JetonsAleatoires.nouveau();
    String empreinte = JetonsAleatoires.empreinte(jeton);
    LocalDateTime maintenant = maintenant();
    Duration validite;
    if (etape == EtapeConnexion.CODE_EMAIL) {
      validite = VALIDITE_CODE_EMAIL;
      String code = JetonsAleatoires.codeChiffres();
      jetons.save(JetonUtilisateur.codeEmail(utilisateur, empreinte, maintenant.plus(validite),
          empreinteCode(empreinte, code), maintenant));
      envoyerCodeConnexion(utilisateur, code, maintenant, maintenant.plus(validite));
    } else {
      validite = proprietes.dureeJetonEtape();
      jetons.save(JetonUtilisateur.etape(utilisateur, etape, empreinte,
          maintenant.plus(validite)));
    }
    Integer tentatives = estEtapeCode(etape)
        ? utilisateur.tentativesRestantes(proprietes.maxEchecs()) : null;
    return ResultatConnexion.etape(etape, jeton, validite.toSeconds(), identite(utilisateur),
        tentatives);
  }

  private ResultatConnexion ouvrirSession(Utilisateur utilisateur, String adresseIp,
      CanalSession canal) {
    LocalDateTime maintenant = maintenant();
    utilisateur.reinitialiserEchecs();
    utilisateur.enregistrerConnexion(maintenant);
    revoquerJetonsEtape(utilisateur);
    ecoleDeConnexion(utilisateur).ifPresent(utilisateur::choisirEcole);
    String jetonRenouvellement = JetonsAleatoires.nouveau();
    SessionUtilisateur session = sessions.save(new SessionUtilisateur(utilisateur,
        JetonsAleatoires.empreinte(jetonRenouvellement), maintenant, adresseIp,
        ContexteRequete.appareil(), canal));
    journaliser(utilisateur, "CONNEXION_REUSSIE", detailCanal(canal));
    return ResultatConnexion.ouverte(jetonsSession(utilisateur, session, jetonRenouvellement),
        identite(utilisateur));
  }

  private JetonsSession jetonsSession(Utilisateur utilisateur, SessionUtilisateur session,
      String jetonRenouvellement) {
    EmetteurJetonAcces.JetonAcces acces = emetteur.emettre(utilisateur, session, horloge.instant());
    Duration restant = Duration.between(maintenant(),
        session.finAuPlusTard(proprietes.dureeMaxSession()));
    return new JetonsSession(acces.valeur(), acces.expireDans(), jetonRenouvellement, restant);
  }

  /** Jeton d'étape valable, de l'étape attendue, d'un compte encore accessible. */
  private JetonUtilisateur jetonEtape(String jetonEtape, EtapeConnexion... attendues) {
    if (jetonEtape == null || jetonEtape.isBlank()) {
      throw EchecAuthentificationException.jetonEtapeInvalide();
    }
    LocalDateTime maintenant = maintenant();
    JetonUtilisateur jeton = jetons
        .findByEmpreinteAndType(JetonsAleatoires.empreinte(jetonEtape), TypeJeton.ETAPE_CONNEXION)
        .filter(j -> j.estValide(maintenant) && List.of(attendues).contains(j.getEtape()))
        .orElseThrow(EchecAuthentificationException::jetonEtapeInvalide);
    if (jeton.getUtilisateur().estVerrouille(maintenant)) {
      throw EchecAuthentificationException.jetonEtapeInvalide();
    }
    verifierAcces(jeton.getUtilisateur());
    return jeton;
  }

  /** Code TOTP faux : échec compté avec les mots de passe faux. */
  private EchecAuthentificationException refuserCode(Utilisateur utilisateur) {
    return refuserCode(utilisateur, EtapeConnexion.CODE_TOTP);
  }

  /** Code TOTP ou code e-mail faux : échec compté avec les mots de passe faux. */
  private EchecAuthentificationException refuserCode(Utilisateur utilisateur,
      EtapeConnexion etape) {
    journaliserSansAuteur(utilisateur, "CONNEXION_ECHOUEE",
        etape == EtapeConnexion.CODE_EMAIL ? "Code e-mail incorrect" : "Code TOTP incorrect");
    if (compterEchec(utilisateur, maintenant())) {
      return EchecAuthentificationException.compteVerrouille(utilisateur.getVerrouilleJusqua());
    }
    return EchecAuthentificationException.codeInvalide(
        utilisateur.tentativesRestantes(proprietes.maxEchecs()));
  }

  /** Compte un échec ; au verrouillage, révoque le jeton d'étape et prévient le titulaire. */
  private boolean compterEchec(Utilisateur utilisateur, LocalDateTime maintenant) {
    return echecs.compter(utilisateur, maintenant);
  }

  private void verifierAcces(Utilisateur utilisateur) {
    if (!utilisateur.isActif() || !utilisateur.estAdministrateurPlateforme()
        && utilisateur.getRattachements().stream().noneMatch(r -> r.estUtilisable())) {
      throw EchecAuthentificationException.compteDesactive();
    }
    if (!utilisateur.estAdministrateurPlateforme() && ecoleDeConnexion(utilisateur).isEmpty()) {
      throw EchecAuthentificationException.ecoleSuspendue();
    }
  }

  private boolean accesOuvert(Utilisateur utilisateur) {
    return utilisateur.isActif() && (utilisateur.estAdministrateurPlateforme()
        || ecoleDeConnexion(utilisateur).isPresent());
  }

  // --- Écoles du compte (décision 0044) ---

  /** Écoles accessibles du compte (décision 0044). */
  List<Long> ecolesAccessibles(Utilisateur utilisateur) {
    return EcolesAccessibles.liste(utilisateur, ecoles).stream().map(InfosEcole::id).toList();
  }

  /** École où s'ouvre la session (décision 0044). */
  Optional<Long> ecoleDeConnexion(Utilisateur utilisateur) {
    return EcolesAccessibles.deConnexion(utilisateur, ecoles);
  }

  /** École des courriels, de l'identité et du journal : celle de la connexion, sinon l'origine. */
  private Long ecoleDe(Utilisateur utilisateur) {
    return utilisateur.estAdministrateurPlateforme() ? null
        : ecoleDeConnexion(utilisateur).orElse(utilisateur.getEcoleId());
  }

  /** Un seul jeton d'étape actif par compte. */
  private void revoquerJetonsEtape(Utilisateur utilisateur) {
    jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(utilisateur.getId(),
        TypeJeton.ETAPE_CONNEXION).forEach(JetonUtilisateur::revoquer);
  }

  // --- Identité, courriel et journal ---

  private Optional<Utilisateur> trouverParEmail(String email) {
    try {
      return utilisateurs.findByEmail(Utilisateur.normaliserEmail(email));
    } catch (RegleMetierException adresseInvalide) {
      return Optional.empty();
    }
  }

  private IdentiteConnexion identite(Utilisateur utilisateur) {
    Optional<InfosEcole> ecole = ecoles.infos(ecoleDe(utilisateur));
    return new IdentiteConnexion(utilisateur.getPrenom(), utilisateur.getNom(),
        utilisateur.getEmail(), ecole.map(InfosEcole::nom).orElse(null),
        ecole.map(InfosEcole::sigle).orElse(null));
  }

  private String emetteurTotp(Utilisateur utilisateur) {
    return ecoles.infos(ecoleDe(utilisateur))
        .map(ecole -> EMETTEUR_TOTP + " (" + ecole.sigle() + ")")
        .orElse(EMETTEUR_TOTP);
  }

  /** Courriel « Code de connexion » (décision 0038) ; le code n'est jamais journalisé. */
  private void envoyerCodeConnexion(Utilisateur utilisateur, String code,
      LocalDateTime demandeLe, LocalDateTime expireLe) {
    Optional<InfosEcole> ecole = ecoles.infos(ecoleDe(utilisateur));
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", utilisateur.getPrenom() + " " + utilisateur.getNom());
    variables.put("email", utilisateur.getEmail());
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    variables.put("code", code);
    variables.put("demandeLe", FormatDates.dateHeure(demandeLe, zone));
    variables.put("heureLimite", FormatDates.heure(expireLe, zone));
    ContexteEcole.executerPour(ecoleDe(utilisateur), () -> {
      notifications.envoyer(new DemandeCourriel(utilisateur.getEmail(),
          TypeCourriel.CODE_CONNEXION, variables));
      return null;
    });
  }

  /** Courriel « Réinitialisation du mot de passe » ; le jeton n'apparaît que dans le lien. */
  private void envoyerCourrielReinitialisation(Utilisateur utilisateur, String jeton,
      LocalDateTime demandeLe, LocalDateTime expireLe) {
    Optional<InfosEcole> ecole = ecoles.infos(ecoleDe(utilisateur));
    ZoneId zone = ZoneId.of(ecole.map(InfosEcole::fuseauHoraire)
        .orElse(proprietes.fuseauHorairePlateforme()));
    Map<String, Object> variables = new HashMap<>();
    variables.put("nomComplet", utilisateur.getPrenom() + " " + utilisateur.getNom());
    variables.put("email", utilisateur.getEmail());
    ecole.ifPresent(e -> {
      variables.put("nomEcole", e.nom());
      variables.put("sigleEcole", e.sigle());
    });
    variables.put("demandeLe", FormatDates.dateHeure(demandeLe, zone));
    variables.put("heureLimite", FormatDates.heure(expireLe, zone));
    variables.put("lien", LiensClient.pour(proprietes, utilisateur.estAdministrateurPlateforme(),
        Optional.empty(), "/reinitialisation?jeton=" + jeton));
    ContexteEcole.executerPour(ecoleDe(utilisateur), () -> {
      notifications.envoyer(new DemandeCourriel(utilisateur.getEmail(),
          TypeCourriel.REINITIALISATION, variables));
      return null;
    });
  }

  /**
   * Journal de M1, dans l'école du compte, pour une action où le compte vient de prouver son
   * identité (session ouverte, lien utilisé, déconnexion) : il en est l'auteur. Les routes de la
   * connexion sont publiques, la requête n'a donc pas de jeton d'accès qui le désigne. Jamais de
   * mot de passe, de jeton ni de secret.
   */
  private void journaliser(Utilisateur utilisateur, String action, String resume) {
    ecrireJournal(utilisateur, utilisateur.getId(), action, resume);
  }

  /**
   * Comme {@link #journaliser}, sans auteur : rien ne prouve qui a fait la tentative (connexion
   * échouée, réemploi d'un jeton). Le compte visé reste l'objet de l'entrée.
   */
  private void journaliserSansAuteur(Utilisateur utilisateur, String action, String resume) {
    ecrireJournal(utilisateur, null, action, resume);
  }

  private void ecrireJournal(Utilisateur utilisateur, Long auteurId, String action,
      String resume) {
    Long ecoleId = utilisateur == null ? null : ecoleDe(utilisateur);
    Long utilisateurId = utilisateur == null ? null : utilisateur.getId();
    ContexteEcole.executerPour(ecoleId, () -> {
      audit.journaliserPour(auteurId, action, ENTITE, utilisateurId, resume);
      return null;
    });
  }

  // Versions du site web (canal WEB). Déclarées ici, et non comme méthodes par défaut de
  // l'interface, pour que le @Transactional de la classe s'applique : le journal exige une
  // transaction ouverte (Propagation.MANDATORY).

  @Override
  public ResultatConnexion connecter(String email, String motDePasse, String adresseIp) {
    return connecter(email, motDePasse, adresseIp, CanalSession.WEB);
  }

  @Override
  public ResultatConnexion verifierCode(String jetonEtape, String codeTotp) {
    return verifierCode(jetonEtape, codeTotp, CanalSession.WEB);
  }

  @Override
  public ResultatConnexion changerMotDePasseInitial(String jetonEtape, String nouveauMotDePasse) {
    return changerMotDePasseInitial(jetonEtape, nouveauMotDePasse, CanalSession.WEB);
  }

  @Override
  public ResultatConnexion confirmerEnrolement(String jetonEtape, String codeTotp) {
    return confirmerEnrolement(jetonEtape, codeTotp, CanalSession.WEB);
  }

  /** Détail du journal pour les connexions (décision 0008) : « Canal : WEB » ou « Canal : MOBILE ». */
  static String detailCanal(CanalSession canal) {
    return "Canal : " + canal.name();
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.now(horloge);
  }
}
