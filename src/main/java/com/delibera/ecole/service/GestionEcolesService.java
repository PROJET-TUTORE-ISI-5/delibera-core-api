package com.delibera.ecole.service;

import com.delibera.ecole.service.VuesEcole.Administrateur;
import com.delibera.ecole.service.VuesEcole.EcoleVue;
import com.delibera.ecole.service.VuesEcole.FicheEcole;
import com.delibera.ecole.service.VuesEcole.NouvelAdministrateur;
import com.delibera.ecole.service.VuesEcole.NouvelleEcole;
import com.delibera.ecole.service.VuesEcole.UtilisationPlateforme;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Écoles clientes, depuis la console de la plateforme (CU15, BF19). Réservé à l'administrateur de
 * la plateforme, qui ne voit que des volumes (BNF13).
 */
public interface GestionEcolesService {

  /**
   * Crée une école active et son premier administrateur, qui reçoit un lien d'activation (72 h),
   * ou une invitation (7 jours) si l'adresse est celle d'un compte d'une autre école (0045).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_ECOLE_DEJA_UTILISE},
   *     {@code EMAIL_DEJA_UTILISE} pour l'adresse de la plateforme (rien n'est créé)
   * @throws com.delibera.commun.erreur.RegleMetierException {@code FUSEAU_HORAIRE_INVALIDE},
   *     {@code SIGLE_INVALIDE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue creer(NouvelleEcole ecole, NouvelAdministrateur administrateur);

  /**
   * Donne un administrateur de plus à l'école (décision 0045), même après l'activation du
   * premier : compte créé avec un lien d'activation, ou compte d'une autre école invité.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code EMAIL_DEJA_UTILISE},
   *     {@code COMPTE_DEJA_DANS_L_ECOLE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Administrateur inviterAdministrateur(Long ecoleId, NouvelAdministrateur administrateur);

  /**
   * Remplace un administrateur qui n'a pas encore rejoint l'école (décision 0045) : mauvaise
   * adresse, lien jamais ouvert. L'ancien lien ne vaut plus.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code ADMINISTRATEUR_DEJA_ACTIF},
   *     {@code EMAIL_DEJA_UTILISE}, {@code COMPTE_DEJA_DANS_L_ECOLE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code COMPTE_PARTAGE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Administrateur remplacerAdministrateur(Long ecoleId, Long utilisateurId,
      NouvelAdministrateur administrateur);

  /**
   * Renvoie son lien à un administrateur qui n'a pas encore rejoint l'école (décision 0045).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code ADMINISTRATEUR_DEJA_ACTIF}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Administrateur renvoyerLienAdministrateur(Long ecoleId, Long utilisateurId);

  /** Écoles de la plateforme. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Page<EcoleVue> lister(Pageable page);

  /** Une école. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue lire(Long ecoleId);

  /** Modifie le nom, le fuseau ou la double authentification ; un champ nul ne change pas. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue modifier(Long ecoleId, String nom, String fuseauHoraire,
      Boolean doubleAuthentification);

  /**
   * Corrige un ancien code qui ne peut pas servir d'adresse (« _ », « - » au bord ou code réservé),
   * une seule fois : le nouveau code, lui, ne se modifie plus (décision 0053). Journalisé
   * (ECOLE_MODIFIEE).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code CODE_ECOLE_NON_MODIFIABLE},
   *     {@code CODE_ECOLE_INVALIDE}, {@code CODE_ECOLE_RESERVE}
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_ECOLE_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue corrigerCode(Long ecoleId, String nouveauCode);

  /**
   * Suspend l'école : ses utilisateurs ne peuvent plus se connecter et leurs sessions sont
   * révoquées. Ses données sont conservées. Sans effet sur une école déjà suspendue.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code MOTIF_OBLIGATOIRE}
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue suspendre(Long ecoleId, String motif);

  /** Réactive l'école ; sans effet sur une école active. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue reactiver(Long ecoleId);

  /**
   * Dépose ou remplace le logo de l'école (décision 0034), à la création ou plus tard.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code LOGO_FORMAT_INVALIDE},
   *     {@code LOGO_TROP_VOLUMINEUX} : le logo actuel reste en place
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue changerLogo(Long ecoleId, byte[] contenu, String nomFichier);

  /** Retire le logo de l'école ; sans effet sans logo. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  EcoleVue retirerLogo(Long ecoleId);

  /**
   * Logo de l'école.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException école ou logo absent
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Logo logo(Long ecoleId);

  /** Informations, administrateurs, utilisation et historique {@code ECOLE_*}. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  FicheEcole fiche(Long ecoleId);

  /**
   * Tableau de bord de la console.
   *
   * @param nombreDeMois mois couverts, mois en cours compris (1 à 24)
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  UtilisationPlateforme utilisationPlateforme(int nombreDeMois);
}
