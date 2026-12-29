package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.EtatDecision;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Dossiers des étudiants en séance : consultation (CU05), décisions et relèvements du jury
 * (CU06). Les droits viennent d'un rôle ou de la qualité de jury : la permission est vérifiée
 * dans le service (décision 0019). Seul un membre du jury statue ou relève une note.
 */
public interface DossierService {

  /**
   * Données du relevé de situation (DOSSIER_CONSULTER, décision 0027) : la version demandée de la
   * situation de l'étudiant, celle en vigueur sans {@code version}.
   *
   * @param situationId une version quelconque de la situation de l'étudiant
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException version inconnue
   */
  @PreAuthorize("isAuthenticated()")
  DonneesReleve donneesReleve(Long situationId, Integer version);

  /**
   * Données du relevé en vigueur pour le portail étudiant (décision 0048), sans permission du
   * personnel : le portail a vérifié que la situation est celle de l'étudiant connecté et que ses
   * résultats sont publiés.
   */
  @PreAuthorize("hasAuthority('ETUDIANT')")
  DonneesReleve donneesRelevePourEtudiant(Long situationId);

  /** Une version de la situation d'un étudiant, avec tout son détail (DOSSIER_CONSULTER). */
  @PreAuthorize("isAuthenticated()")
  DossierVue dossier(Long situationId);

  /**
   * Décision du jury sur la proposition de la version en vigueur (DOSSIER_STATUER, membre du
   * jury). Une seconde décision sur la même proposition la remplace.
   *
   * @param verrou verrou de la situation lue par le client
   * @throws com.delibera.commun.erreur.ConflitException {@code MODIFICATION_CONCURRENTE} si la
   *     situation a changé
   * @throws com.delibera.commun.erreur.RegleMetierException {@code MOTIF_OBLIGATOIRE},
   *     {@code DECISION_INVALIDE}, {@code UE_EXIGEES_INCOHERENTES},
   *     {@code TRANSITION_INTERDITE}, {@code DELIBERATION_NON_MODIFIABLE}
   */
  @PreAuthorize("isAuthenticated()")
  DossierVue statuer(Long propositionId, EtatDecision etat, String motif,
      List<Long> maquetteUeIds, int verrou);

  /**
   * Confirme d'un coup des propositions en vigueur, avec un motif commun (BF12, décision 0019) :
   * aucune ne doit être A_DELIBERER ni déjà décidée. Tout ou rien.
   *
   * @return nombre de décisions enregistrées
   * @throws com.delibera.commun.erreur.RegleMetierException {@code MOTIF_OBLIGATOIRE},
   *     {@code DECISION_INVALIDE}
   */
  @PreAuthorize("isAuthenticated()")
  int confirmerEnLot(Long deliberationId, List<Long> propositionIds, String motif);

  /**
   * Relève la note d'un EC non validé de la version en vigueur, puis recalcule la situation
   * dans une nouvelle version (DOSSIER_STATUER, membre du jury). La note d'origine ne change
   * pas.
   *
   * @return dossier de la nouvelle version
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RELEVEMENT_INVALIDE},
   *     {@code MOTIF_OBLIGATOIRE}, {@code TRANSITION_INTERDITE}
   */
  @PreAuthorize("isAuthenticated()")
  DossierVue relever(Long resultatEcId, BigDecimal nouvelleNote, String motif, int verrou);

  /**
   * Recalcule un dossier pendant une réouverture (CU14, décision 0023), après l'import d'une
   * note corrigée : nouvelle version avec les notes actuelles et les relèvements. Membre du jury
   * (DOSSIER_STATUER) ou PREDELIB_LANCER ; motif obligatoire ; journal RECALCUL_SITUATION.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code TRANSITION_INTERDITE} hors
   *     réouverture, {@code MOTIF_OBLIGATOIRE}
   * @throws com.delibera.commun.erreur.ConflitException {@code MODIFICATION_CONCURRENTE}
   */
  @PreAuthorize("isAuthenticated()")
  DossierVue recalculer(Long situationId, String motif, int verrou);
}
