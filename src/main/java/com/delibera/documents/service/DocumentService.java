package com.delibera.documents.service;

import com.delibera.calcul.domaine.EtatDecision;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/** Documents d'une délibération (M8, CU09). */
public interface DocumentService {

  /**
   * Génère une nouvelle version du PV (PV_GENERER), après la pré-délibération. Hors séance et
   * avant la clôture (délibération pré-délibérée ou rouverte), c'est un projet. Le numéro est
   * attribué à la première version, puis repris.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_INTERDITE} avant
   *     la pré-délibération ; {@code PV_DEJA_SIGNE} si la dernière version est signée et que les
   *     données n'ont pas changé depuis
   */
  @PreAuthorize("isAuthenticated()")
  ProcesVerbalVue genererPV(Long deliberationId);

  /** Versions du PV, la plus récente d'abord (PV_GENERER ou DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  List<ProcesVerbalVue> procesVerbaux(Long deliberationId);

  /**
   * PDF d'une version du PV (PV_GENERER ou DOSSIER_CONSULTER).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code PV_ALTERE} si le fichier ne
   *     correspond plus à son empreinte
   */
  @PreAuthorize("isAuthenticated()")
  FichierDocument fichierPV(Long pvId);

  /**
   * Enregistre la signature du président du jury sur la dernière version du PV, pendant la séance
   * ou après la clôture, si les données n'ont pas changé depuis la génération.
   *
   * @throws com.delibera.commun.erreur.AccesRefuseException si l'utilisateur n'est pas le
   *     président du jury
   * @throws com.delibera.commun.erreur.RegleMetierException {@code PV_NON_SIGNABLE}
   */
  @PreAuthorize("isAuthenticated()")
  ProcesVerbalVue signerPV(Long pvId);

  /**
   * Listes par décision d'une délibération clôturée (PV_GENERER), en PDF ou en XLSX : une liste,
   * ou toutes sans {@code etat}. La liste des admis ({@code ADMIS}) réunit les admis et les admis
   * après rattrapage.
   *
   * @param etat {@code ADMIS}, {@code SOUS_CONDITION}, {@code AJOURNE} ou
   *     {@code BLOQUE_POUR_DETTE} ; {@code null} pour toutes
   * @param format {@code pdf} (par défaut) ou {@code xlsx}
   * @throws com.delibera.commun.erreur.RegleMetierException {@code LISTES_INDISPONIBLES} avant
   *     la clôture ; {@code LISTE_INCONNUE} ; {@code FORMAT_INCONNU}
   */
  @PreAuthorize("isAuthenticated()")
  FichierDocument listes(Long deliberationId, EtatDecision etat, String format);

  /**
   * Relevé de situation en PDF (DOSSIER_CONSULTER, décision 0027) : la version demandée de la
   * situation de l'étudiant, celle en vigueur sans {@code version}. Document d'information : seul
   * le PV signé fait foi.
   *
   * @param situationId une version quelconque de la situation de l'étudiant
   */
  @PreAuthorize("isAuthenticated()")
  FichierDocument releve(Long situationId, Integer version);

  /**
   * Relevé en vigueur pour le portail étudiant (décision 0048) : le portail a vérifié que la
   * situation est celle de l'étudiant connecté et que ses résultats sont publiés.
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  FichierDocument releveEtudiant(Long situationId);

  /**
   * Statistiques des délibérations pré-délibérées (CU10, décision 0028), sur celles où
   * l'utilisateur a STATS_CONSULTER, filtrées par année, niveau et filière. Sans donnée
   * nominative ; provisoires si une délibération n'est pas clôturée.
   *
   * @throws com.delibera.commun.erreur.AccesRefuseException si des délibérations correspondent
   *     au filtre mais qu'aucune n'est accessible
   */
  @PreAuthorize("isAuthenticated()")
  Statistiques statistiques(Long anneeId, Long niveauId, Long filiereId);

  /**
   * Statistiques « UE et rattrapage » (décision 0031), sur les mêmes délibérations et avec les
   * mêmes filtres et le même contrôle d'accès que {@link #statistiques}.
   */
  @PreAuthorize("isAuthenticated()")
  StatistiquesRattrapage statistiquesRattrapage(Long anneeId, Long niveauId, Long filiereId);

  /**
   * Statistiques « Décisions du jury » (décision 0031), sur les mêmes délibérations et avec les
   * mêmes filtres et le même contrôle d'accès que {@link #statistiques}.
   */
  @PreAuthorize("isAuthenticated()")
  StatistiquesJury statistiquesJury(Long anneeId, Long niveauId, Long filiereId);

  /**
   * Export XLSX des statistiques (STATS_CONSULTER) ; la feuille nominative « Décisions du jury »
   * ne porte que sur les délibérations où l'utilisateur a aussi DOSSIER_CONSULTER, et n'existe
   * pas s'il n'en a aucune. Journal : STATISTIQUES_EXPORTEES.
   */
  @PreAuthorize("isAuthenticated()")
  FichierDocument exporterStatistiques(Long anneeId, Long niveauId, Long filiereId);
}
