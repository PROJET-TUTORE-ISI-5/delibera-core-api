package com.delibera.deliberation.service;

import com.delibera.importation.domaine.StatutNote;
import java.math.BigDecimal;
import java.util.List;

/**
 * Écran « Résultats de rattrapage » d'une délibération (CU07, décision 0032). Lecture :
 * {@code RATTRAPAGE_SAISIR} ou {@code DOSSIER_CONSULTER} (le jury l'a). Saisie, confirmation et
 * exclusion : {@code RATTRAPAGE_SAISIR}, tant que la séance n'est pas ouverte.
 */
public interface RattrapageService {

  /**
   * Notes attendues et notes saisies.
   *
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException délibération inconnue
   * @throws com.delibera.commun.erreur.AccesRefuseException ni l'une ni l'autre permission
   */
  RattrapageVue lire(Long deliberationId);

  /**
   * Enregistre plusieurs notes de rattrapage, toutes ou aucune. Une note identique à la note
   * active est sans effet ; une autre la remplace (journal {@code NOTE_REMPLACEE}).
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RATTRAPAGE_CLOS} (séance
   *     ouverte, délibération clôturée ou rouverte), {@code NOTE_INVALIDE},
   *     {@code RATTRAPAGE_NON_PREVU}, {@code SESSION_ABSENTE}, {@code ANNEE_NON_OUVERTE}
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException inscription hors de la
   *     délibération
   */
  RattrapageVue saisir(Long deliberationId, List<Saisie> saisies);

  /**
   * Garde une note signalée.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RATTRAPAGE_CLOS},
   *     {@code NOTE_NON_SIGNALEE}
   */
  RattrapageVue confirmer(Long deliberationId, Long noteId);

  /**
   * Exclut une note signalée ou confirmée : le calcul reprend la session normale.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code RATTRAPAGE_CLOS},
   *     {@code NOTE_NON_SIGNALEE}
   */
  RattrapageVue exclure(Long deliberationId, Long noteId);

  /** Note à enregistrer : valeur présente si et seulement si le statut est PRESENT. */
  record Saisie(Long inscriptionPedagogiqueId, BigDecimal valeur, StatutNote statut) {}
}
