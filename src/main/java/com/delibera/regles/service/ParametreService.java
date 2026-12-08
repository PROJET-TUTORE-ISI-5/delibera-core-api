package com.delibera.regles.service;

import com.delibera.regles.service.VuesRegles.DonneesParametres;
import com.delibera.regles.service.VuesRegles.DonneesReglages;
import com.delibera.regles.service.VuesRegles.JeuParametresVue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Jeux de paramètres de délibération de l'école courante (CU13, BF17) : création, versions,
 * activation. Permission {@code PARAM_GERER} ; chaque changement est journalisé (BNF03).
 */
public interface ParametreService {

  /** Tous les jeux, toutes années, avec les niveaux que chaque jeu actif couvre (A2). */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  Page<JeuParametresVue> lister(Pageable page);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException jeu inconnu */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  JeuParametresVue lire(Long jeuId);

  /**
   * Crée le brouillon de la version 1 d'un jeu.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code PORTEE_DEJA_COUVERTE} : un jeu
   *     existe déjà pour cette année et cette portée
   * @throws com.delibera.commun.erreur.RegleMetierException {@code PORTEE_INVALIDE},
   *     {@code NOTE_ELIMINATOIRE_INVALIDE}
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  JeuParametresVue creer(DonneesParametres donnees);

  /**
   * Remplace les réglages d'un brouillon, ou d'un jeu actif qu'aucune délibération n'a figé.
   * L'année et la portée ne changent pas.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code PARAMETRES_NON_MODIFIABLES}
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  JeuParametresVue modifier(Long jeuId, DonneesParametres donnees);

  /**
   * Crée le brouillon de la version suivante, même année et même portée (CU13, scénario
   * alternatif).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code BROUILLON_EXISTANT}
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  JeuParametresVue nouvelleVersion(Long jeuId, DonneesReglages donnees);

  /**
   * Active un brouillon ; le jeu actif de même année et même portée est archivé.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code PARAMETRES_NON_ACTIVABLES}
   */
  @PreAuthorize("hasAuthority('PARAM_GERER')")
  JeuParametresVue activer(Long jeuId);

  /**
   * Jeu qui s'applique à un niveau pour une année (algorithme A2).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code AUCUN_PARAMETRE_ACTIF}
   */
  @PreAuthorize("hasAnyAuthority('PARAM_GERER', 'PREDELIB_LANCER')")
  JeuParametresVue applicable(Long anneeId, Long niveauId);
}
