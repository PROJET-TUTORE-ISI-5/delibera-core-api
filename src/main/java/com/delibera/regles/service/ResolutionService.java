package com.delibera.regles.service;

import com.delibera.regles.domaine.ParametreDeliberation;
import com.delibera.regles.domaine.ReglePassage;
import java.util.List;
import java.util.Optional;

/**
 * Choix de la règle et des paramètres applicables (algorithme A2, interface
 * {@code ResolutionService} du cahier de conception §6.1.8), pour M6 et M7.
 *
 * <p>Signatures simplifiées (décision 0007) : {@code InscriptionAnnuelle} et {@code Deliberation}
 * n'existent pas encore ; M7 ajoutera celles du cahier par-dessus. Renvoie des entités, à
 * utiliser dans la transaction de l'appelant. Aucune route ne l'expose directement, d'où
 * l'absence de {@code @PreAuthorize}. Ne voit que l'école courante (filtre d'isolation).
 */
public interface ResolutionService {

  String AUCUN_PARAMETRE_ACTIF = "AUCUN_PARAMETRE_ACTIF";

  /**
   * Jeu actif le plus précis pour le niveau et l'année : niveau, puis cycle, puis école.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code AUCUN_PARAMETRE_ACTIF}
   *     (CU04, scénario alternatif)
   * @throws com.delibera.commun.erreur.RessourceIntrouvableException niveau inconnu
   */
  ParametreDeliberation parametresApplicables(Long anneeId, Long niveauId);

  /**
   * Règle active la plus précise pour un étudiant du niveau : celle de sa spécialité, puis celle
   * de sa filière, puis la règle générale du niveau.
   *
   * @param filiereId filière de l'étudiant, ou {@code null}
   * @param specialiteId spécialité de l'étudiant, ou {@code null}
   * @return vide si aucune règle ne s'applique : le dossier est bloqué
   */
  Optional<ReglePassage> regleApplicable(Long niveauId, Long filiereId, Long specialiteId);

  /**
   * Règles actives partant d'un niveau, toutes portées (niveau, filières, spécialités) : celles
   * qu'une délibération fige à son premier lancement (M7, A1).
   */
  List<ReglePassage> reglesActives(Long niveauId);
}
