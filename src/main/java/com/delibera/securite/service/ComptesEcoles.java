package com.delibera.securite.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Comptes vus par M2 : administrateurs d'une école (décision 0045), révocation des sessions à la
 * suspension, volumes de comptes pour la console (CU15) et pour les réglages de l'école. Appelée
 * par M2 seulement ; aucune route ne l'expose. Ne renvoie que des nombres et l'identité des
 * administrateurs (BNF13).
 */
public interface ComptesEcoles {

  /**
   * Donne à l'école son premier administrateur, comme {@link #inviterAdministrateur}.
   *
   * @return identifiant du compte
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Long creerAdministrateurInitial(Long ecoleId, String email, String prenom, String nom);

  /**
   * Vérifie, avant de créer l'école, que l'adresse peut recevoir le rôle d'administrateur : libre,
   * ou celle d'un compte d'une autre école, qui sera invité (décision 0045).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE} pour
   *     l'administrateur de la plateforme
   * @throws com.delibera.commun.erreur.RegleMetierException {@code EMAIL_INVALIDE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  void exigerAdresseAdministrateur(String email);

  /**
   * Administrateurs de l'école (décision 0045) : comptes rattachés, même sur invitation, qui ont
   * le rôle prédéfini « Administrateur d'école » aujourd'hui. Du plus ancien au plus récent.
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  List<AdministrateurEcole> administrateurs(Long ecoleId);

  /**
   * Donne un administrateur à l'école depuis la console (décision 0045), rôle « Administrateur
   * d'école » sur toute l'école, dès aujourd'hui et sans fin. Adresse libre : un compte de l'école
   * est créé et reçoit son lien d'activation (72 h). Adresse d'un compte d'une autre école : ce
   * compte est invité (décision 0044, lien de 7 jours) ; son identité ne change pas.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE} (adresse de
   *     l'administrateur de la plateforme), {@code COMPTE_DEJA_DANS_L_ECOLE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  AdministrateurEcole inviterAdministrateur(Long ecoleId, String email, String prenom,
      String nom);

  /**
   * Remplace un administrateur qui n'a pas encore rejoint l'école (décision 0045) : compte jamais
   * activé ou invitation non acceptée. Adresse libre ou inchangée : le compte en attente prend la
   * nouvelle identité et un nouveau lien ; l'ancien lien ne vaut plus. Adresse d'un autre compte,
   * ou administrateur invité : le compte en attente est supprimé (l'invitation est retirée) et
   * l'adresse reçoit le rôle comme avec {@link #inviterAdministrateur}.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException pas un administrateur de
   *     l'école
   * @throws com.delibera.commun.erreur.ConflitException {@code ADMINISTRATEUR_DEJA_ACTIF},
   *     {@code EMAIL_DEJA_UTILISE}, {@code COMPTE_DEJA_DANS_L_ECOLE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code COMPTE_PARTAGE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  AdministrateurEcole remplacerAdministrateur(Long ecoleId, Long utilisateurId, String email,
      String prenom, String nom);

  /**
   * Renvoie le lien d'un administrateur en attente : activation (72 h) ou invitation (7 jours).
   * Les liens précédents ne valent plus.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException pas un administrateur de
   *     l'école
   * @throws com.delibera.commun.erreur.ConflitException {@code ADMINISTRATEUR_DEJA_ACTIF}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  AdministrateurEcole renvoyerLienAdministrateur(Long ecoleId, Long utilisateurId);

  /**
   * Révoque les sessions ouvertes et les jetons d'étape de tous les comptes de l'école.
   *
   * @return nombre de sessions révoquées
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  int revoquerSessions(Long ecoleId);

  /** Comptes de chaque école, par état ; une école sans compte est absente. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Map<Long, NombreComptes> comptesParEcole();

  /** Comptes de l'école, par état. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  NombreComptes comptes(Long ecoleId);

  /**
   * Comptes non désactivés de l'école du jeton, activés ou non : nombre affiché avant d'activer la
   * double authentification (« Paramétrer son école »).
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  long nombreComptesActifsEcoleCourante();

  /**
   * Nombre de comptes d'une école, par état.
   *
   * @param actifs comptes activés et non désactivés
   * @param enAttenteActivation comptes sans mot de passe, non désactivés
   * @param desactives comptes désactivés
   */
  record NombreComptes(long actifs, long enAttenteActivation, long desactives) {

    public static final NombreComptes AUCUN = new NombreComptes(0, 0, 0);

    public long total() {
      return actifs + enAttenteActivation + desactives;
    }
  }

  /**
   * Administrateur d'une école, pour la fiche de la console (décision 0045).
   *
   * @param statut {@code INVITATION_ENVOYEE} tant que l'invitation n'est pas acceptée
   * @param derniereConnexion nulle s'il ne s'est jamais connecté, ou s'il est invité
   * @param applicationEnregistree vrai si une application d'authentification est enregistrée
   * @param enAttente vrai s'il n'a pas encore rejoint l'école : il peut être remplacé et son lien
   *     renvoyé
   */
  record AdministrateurEcole(Long id, String prenom, String nom, String email,
      StatutCompte statut, Instant derniereConnexion, boolean applicationEnregistree,
      boolean enAttente) {}
}
