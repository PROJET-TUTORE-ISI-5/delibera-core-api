package com.delibera.importation.service;

import com.delibera.importation.domaine.TypeDonneesImport;
import com.delibera.importation.service.VuesImport.ApercuImport;
import com.delibera.importation.service.VuesImport.DonneesValidation;
import com.delibera.importation.service.VuesImport.FichierModele;
import com.delibera.importation.service.VuesImport.FormatModele;
import com.delibera.importation.service.VuesImport.ImportVue;
import com.delibera.importation.service.VuesImport.RapportImport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.multipart.MultipartFile;

/**
 * Import des données de l'école courante (CU03 ; CU07 avec le type {@code NOTES_RATTRAPAGE}) :
 * aperçu, puis validation (cahier de conception §6.1.8, interface {@code IImport}).
 *
 * <p>Permission : {@code DONNEES_IMPORTER}, ou {@code RATTRAPAGE_SAISIR} pour les notes de
 * rattrapage. Rien n'est enregistré avant la validation, et l'enregistrement est atomique. Une
 * note n'est jamais écrasée (BNF04).
 */
public interface ImportService {

  /**
   * Lit le fichier, propose la correspondance des colonnes et détecte les anomalies, sans rien
   * enregistrer d'autre que l'import en attente (gardé 24 heures, décision 0009).
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException année inconnue dans l'école
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_OUVERTE},
   *     {@code FORMAT_NON_RECONNU}, {@code FICHIER_ILLISIBLE}, {@code FICHIER_VIDE},
   *     {@code ENTETES_INVALIDES}
   */
  @PreAuthorize("hasAuthority(#type.permission)")
  ApercuImport analyser(MultipartFile fichier, TypeDonneesImport type, Long anneeId);

  /**
   * Valide un aperçu : contrôle chaque ligne et enregistre, en une seule transaction, les lignes
   * non exclues et sans anomalie.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException import inconnu, ou aperçu
   *     expiré
   * @throws com.delibera.commun.erreur.ConflitException {@code IMPORT_DEJA_VALIDE}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ANNEE_NON_OUVERTE},
   *     {@code CORRESPONDANCE_INVALIDE}, {@code COLONNE_OBLIGATOIRE_ABSENTE},
   *     {@code TYPE_NON_DISPONIBLE}
   */
  @PreAuthorize("@autorisationsImport.peutTraiter(#importId, authentication)")
  RapportImport importer(Long importId, DonneesValidation donnees);

  /** Historique des imports des types que l'utilisateur peut importer. */
  @PreAuthorize("hasAnyAuthority('DONNEES_IMPORTER', 'RATTRAPAGE_SAISIR')")
  Page<ImportVue> lister(TypeDonneesImport type, Long anneeId, Pageable page);

  /** @throws com.delibera.commun.erreur.RessourceIntrouvableException import inconnu */
  @PreAuthorize("@autorisationsImport.peutTraiter(#importId, authentication)")
  ImportVue lire(Long importId);

  /** Modèle téléchargeable d'un type de données (CU03, étape 1). */
  @PreAuthorize("hasAuthority(#type.permission)")
  FichierModele modele(TypeDonneesImport type, FormatModele format);
}
