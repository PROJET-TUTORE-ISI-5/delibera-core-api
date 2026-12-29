package com.delibera.deliberation.service;

import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.deliberation.domaine.MembreJury;
import com.delibera.deliberation.repository.RelevementNoteRepository;
import com.delibera.securite.service.ComptesJury;
import com.delibera.securite.service.ComptesJury.CompteJury;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Contrôles ajoutés par la décision 0046, partagés par l'écran « Prêt à clôturer ? » et par les
 * étapes qu'ils bloquent (ouverture de la séance, clôture, publication).
 */
@Component
class ControlesCloture {

  static final String NOTES_SIGNALEES = "NOTES_SIGNALEES";
  static final String JURY_INACTIF = "JURY_INACTIF";
  static final String PV_NON_SIGNE = "PV_NON_SIGNE";

  /** Au-delà de ce nombre de relèvements sur un étudiant, un avertissement (décision 0046). */
  static final long SEUIL_RELEVEMENTS = 3;

  private final RattrapageServiceImpl rattrapage;
  private final ComptesJury comptes;
  private final RelevementNoteRepository relevements;
  private final SignaturePV signatures;

  ControlesCloture(RattrapageServiceImpl rattrapage, ComptesJury comptes,
      RelevementNoteRepository relevements, SignaturePV signatures) {
    this.rattrapage = rattrapage;
    this.comptes = comptes;
    this.relevements = relevements;
    this.signatures = signatures;
  }

  /** Notes de rattrapage signalées non traitées ; 0 tant que rien n'est figé. */
  long notesSignalees(Deliberation deliberation) {
    return deliberation.aDesVersions() ? rattrapage.signalees(deliberation) : 0;
  }

  /** Membres du jury dont le compte est désactivé ou n'est plus rattaché à l'école. */
  List<MembreJury> juryInactif(Deliberation deliberation) {
    Map<Long, CompteJury> parId = comptes.comptes(deliberation.getJury().stream()
        .map(MembreJury::getUtilisateurId).distinct().toList());
    return deliberation.getJury().stream()
        .filter(m -> parId.get(m.getUtilisateurId()) == null
            || !parId.get(m.getUtilisateurId()).actif())
        .toList();
  }

  /** Étudiants ayant plus de {@link #SEUIL_RELEVEMENTS} relèvements. */
  int relevementsNombreux(Deliberation deliberation) {
    return relevements.etudiantsAuDela(deliberation.getId(), SEUIL_RELEVEMENTS).size();
  }

  /** La dernière version du PV est signée et décrit ces résultats. */
  boolean pvSigne(Deliberation deliberation, DonneesPV donnees) {
    return signatures.signeAJour(deliberation.getId(), donnees);
  }
}
