package com.delibera.securite.service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Comptes vus par M2 : premier administrateur d'une école, révocation des sessions à la suspension,
 * volumes de comptes pour la console (CU15) et pour les réglages de l'école. Appelée par M2
 * seulement ; aucune route ne l'expose. Ne renvoie que des nombres et l'identité de
 * l'administrateur initial (BNF13).
 */
public interface ComptesEcoles {

  /**
   * Crée le premier administrateur d'une école : rôle prédéfini « Administrateur d'école » sur
   * toute l'école, dès aujourd'hui et sans fin, puis envoie son lien d'activation (72 h).
   *
   * @return identifiant du compte créé
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Long creerAdministrateurInitial(Long ecoleId, String email, String prenom, String nom);

  /**
   * Vérifie qu'une adresse est libre sur toute la plateforme, avant de créer l'école.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code EMAIL_INVALIDE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  void exigerAdresseLibre(String email);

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

  /** Premier compte créé dans l'école : son administrateur initial. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Optional<AdministrateurInitial> administrateurInitial(Long ecoleId);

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
   * Administrateur initial d'une école, pour la fiche de la console.
   *
   * @param derniereConnexion nulle s'il ne s'est jamais connecté
   * @param applicationEnregistree vrai si une application d'authentification est enregistrée
   */
  record AdministrateurInitial(Long id, String prenom, String nom, String email,
      StatutCompte statut, Instant derniereConnexion, boolean applicationEnregistree) {}
}
