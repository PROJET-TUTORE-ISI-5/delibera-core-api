package com.delibera.importation.service;

import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import java.util.Collection;
import java.util.List;

/**
 * Lecture des inscriptions, des notes et des acquis pour le calcul (M6) et la délibération (M7),
 * par requêtes groupées (algorithme A1) ; enregistrement des acquis à la clôture (M7).
 *
 * <p>Sans contrôle d'accès : l'appelant (M7) vérifie la permission et le périmètre de son
 * utilisateur. Toutes les lectures passent par le filtre d'isolation de l'école courante.
 */
public interface InscriptionService {

  /** Inscriptions annuelles d'une année et d'un niveau, avec l'étudiant et son placement. */
  List<InscriptionAnnuelle> inscriptions(Long anneeId, Long niveauId);

  /**
   * Inscriptions aux enseignements de ces inscriptions annuelles, avec l'enseignement, son EC et
   * ses types d'évaluation.
   */
  List<InscriptionPedagogique> pedagogiques(Collection<Long> inscriptionAnnuelleIds);

  /**
   * Notes actives (session normale et rattrapage) de ces inscriptions aux enseignements, avec
   * leur évaluation, son type et sa session.
   */
  List<Note> notesActives(Collection<Long> inscriptionPedagogiqueIds);

  /** Acquis de ces étudiants, avec leur EC et leur année. */
  List<AcquisEC> acquis(Collection<Long> etudiantIds);

  /**
   * Enregistre les acquis accordés par une délibération (M7, à la clôture).
   *
   * @throws com.delibera.commun.erreur.ConflitException {@code ACQUIS_EXISTANT} si un EC est déjà
   *     crédité à l'étudiant (T10)
   */
  void enregistrerAcquis(List<AcquisEC> acquis);

  /** Acquis accordés par une délibération (M7), avec l'étudiant et l'EC. */
  List<AcquisEC> acquisDeLaDeliberation(Long deliberationId);

  /**
   * Retire des acquis accordés par une délibération, quand une nouvelle clôture après
   * réouverture ne les confirme plus (M7, décision 0023).
   *
   * @throws IllegalArgumentException si un acquis n'a pas été accordé par une délibération
   */
  void retirerAcquis(List<AcquisEC> acquis);
}
