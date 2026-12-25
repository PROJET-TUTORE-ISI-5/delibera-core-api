package com.delibera.deliberation.service;

import com.delibera.calcul.service.CreditsReputes;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.Reglages;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Crédits réputés acquis (décision 0040), quand le jeu de paramètres le prévoit :
 *
 * <ul>
 *   <li><b>niveaux d'avant l'année précédente</b> (même cycle) : {@code creditsAnnee} par niveau,
 *       diminués des acquis enregistrés dont l'EC n'est pas dans les maquettes de l'année pour le
 *       niveau ou le niveau précédent (ces acquis portent déjà sur ces niveaux anciens) ;
 *   <li><b>redoublant</b> sans acquis enregistré sur son niveau : les EC des UE obligatoires de
 *       son niveau, ouvertes à sa filière, auxquels il n'est pas inscrit cette année.
 * </ul>
 */
@Component
class PresomptionCredits {

  /** Données de la délibération, chargées une fois (A1). */
  record Contexte(boolean actif, int creditsAnnee, int niveauxPresumes, Set<Long> ecsRecents,
      List<MaquetteUE> maquettesNiveau) {

    static final Contexte INACTIF = new Contexte(false, 0, 0, Set.of(), List.of());
  }

  private final ReferentielService referentiel;

  PresomptionCredits(ReferentielService referentiel) {
    this.referentiel = referentiel;
  }

  /** Contexte de la délibération ; inactif si le jeu de paramètres ne prévoit pas la présomption. */
  Contexte contexte(Deliberation deliberation, Reglages reglages) {
    if (reglages == null || !reglages.presumerCreditsAnterieurs()) {
      return Contexte.INACTIF;
    }
    Niveau niveau = deliberation.getNiveau();
    Long anneeId = deliberation.getAnnee().getId();
    List<Niveau> duCycle = referentiel.niveaux().stream()
        .filter(n -> Objects.equals(n.getCycle().getId(), niveau.getCycle().getId())).toList();
    int presumes = (int) duCycle.stream()
        .filter(n -> n.getNumero() < niveau.getNumero() - 1).count();
    List<MaquetteUE> maquettesNiveau = referentiel.maquettes(anneeId, niveau.getId());
    Set<Long> recents = new HashSet<>(ecs(maquettesNiveau));
    duCycle.stream().filter(n -> n.getNumero() == niveau.getNumero() - 1).findFirst()
        .ifPresent(p -> recents.addAll(ecs(referentiel.maquettes(anneeId, p.getId()))));
    return new Contexte(true, reglages.creditsAnnee(), presumes, Set.copyOf(recents),
        maquettesNiveau);
  }

  /** Crédits réputés acquis d'un étudiant. */
  static CreditsReputes calculer(Contexte c, InscriptionAnnuelle ia,
      List<InscriptionPedagogique> pedagogiques, List<AcquisEC> acquis) {
    if (!c.actif()) {
      return CreditsReputes.AUCUN;
    }
    Map<Long, Integer> acquisParEc = new HashMap<>();
    acquis.forEach(a -> acquisParEc.putIfAbsent(a.getEc().getId(), a.getCredits()));

    int anterieurs = 0;
    if (c.niveauxPresumes() > 0) {
      int enregistres = acquisParEc.entrySet().stream()
          .filter(e -> !c.ecsRecents().contains(e.getKey()))
          .mapToInt(Map.Entry::getValue).sum();
      anterieurs = Math.max(0, c.niveauxPresumes() * c.creditsAnnee() - enregistres);
    }

    int redoublement = 0;
    if (ia.getStatut() == StatutInscription.REDOUBLANT) {
      Map<Long, Integer> duNiveau = new HashMap<>();
      c.maquettesNiveau().stream()
          .filter(MaquetteUE::isObligatoire)
          .filter(m -> m.estOuverteA(ia.getFiliere(), ia.getSpecialite()))
          .flatMap(m -> m.getEnseignements().stream())
          .forEach(e -> duNiveau.putIfAbsent(e.getEc().getId(), e.getCredits()));
      boolean donneesReelles = duNiveau.keySet().stream().anyMatch(acquisParEc::containsKey);
      if (!donneesReelles) {
        Set<Long> inscrits = new HashSet<>();
        pedagogiques.forEach(ip -> inscrits.add(ip.getEnseignement().getEc().getId()));
        redoublement = duNiveau.entrySet().stream()
            .filter(e -> !inscrits.contains(e.getKey()))
            .mapToInt(Map.Entry::getValue).sum();
      }
    }
    return new CreditsReputes(anterieurs, redoublement);
  }

  private static Set<Long> ecs(List<MaquetteUE> maquettes) {
    Set<Long> ids = new HashSet<>();
    for (MaquetteUE m : maquettes) {
      for (Enseignement e : m.getEnseignements()) {
        ids.add(e.getEc().getId());
      }
    }
    return ids;
  }
}
