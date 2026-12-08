package com.delibera.regles.service;

import com.delibera.regles.service.VuesRegles.DonneesRegle;
import com.delibera.regles.service.VuesRegles.DonneesVersionRegle;
import com.delibera.regles.service.VuesRegles.ReglePassageVue;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Règles de passage de l'école courante (CU02, BF04) : création, versions, activation.
 *
 * <p>Lecture : {@code REGLE_GERER} ou {@code DOSSIER_CONSULTER} ; écriture : {@code REGLE_GERER}
 * sur le niveau de départ (contrôle A8). Chaque changement est journalisé (BNF03).
 */
public interface RegleService {

  /** Toutes les versions de toutes les règles. */
  @PreAuthorize("hasAnyAuthority('REGLE_GERER', 'DOSSIER_CONSULTER')")
  Page<ReglePassageVue> lister(Pageable page);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException version inconnue */
  @PreAuthorize("hasAnyAuthority('REGLE_GERER', 'DOSSIER_CONSULTER')")
  ReglePassageVue lire(Long regleId);

  /**
   * Versions d'une règle, de la plus récente à la plus ancienne.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException code inconnu
   */
  @PreAuthorize("hasAnyAuthority('REGLE_GERER', 'DOSSIER_CONSULTER')")
  List<ReglePassageVue> versions(String code);

  /**
   * Crée le brouillon de la version 1.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code CODE_REGLE_DEJA_UTILISE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code CONDITIONS_OBLIGATOIRES},
   *     {@code CONDITION_INCOMPLETE}, {@code SEUIL_LIMITE_SANS_DEROGATION},
   *     {@code SEUIL_LIMITE_INVALIDE}, {@code FILIERE_NE_COUVRE_PAS_NIVEAU},
   *     {@code SPECIALITE_HORS_FILIERE}
   */
  @PreAuthorize("hasAuthority('REGLE_GERER')")
  ReglePassageVue creer(DonneesRegle donnees);

  /**
   * Remplace un brouillon. Le code et la portée ne changent que sur une version 1.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code REGLE_NON_MODIFIABLE} hors
   *     brouillon, {@code CODE_REGLE_DEJA_UTILISE}
   */
  @PreAuthorize("hasAuthority('REGLE_GERER')")
  ReglePassageVue modifier(Long regleId, DonneesRegle donnees);

  /**
   * Crée le brouillon de la version suivante de la règle, même code et même portée (CU02,
   * scénario alternatif ; T09). La version source ne change pas.
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code BROUILLON_EXISTANT}
   */
  @PreAuthorize("hasAuthority('REGLE_GERER')")
  ReglePassageVue nouvelleVersion(Long regleId, DonneesVersionRegle donnees);

  /**
   * Active un brouillon ; la règle active de même portée est archivée (OCL porteeUnique).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code REGLE_NON_ACTIVABLE}
   */
  @PreAuthorize("hasAuthority('REGLE_GERER')")
  ReglePassageVue activer(Long regleId);
}
