package com.delibera.deliberation.service;

import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.service.CreditsReputes;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.Filiere;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.Reglages;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Crédits réputés acquis (décisions 0040 et 0042), selon le jeu de paramètres :
 *
 * <ul>
 *   <li><b>niveaux d'avant l'année précédente</b> (même cycle, {@code presumerCreditsAnterieurs})
 *       : {@code creditsAnnee} par niveau, diminués des acquis enregistrés dont l'EC n'est pas
 *       dans les maquettes de l'année pour le niveau ou le niveau précédent ;
 *   <li><b>entrée d'une filière</b> ({@code presumerTroncCommun}) : au premier niveau de sa
 *       filière, l'étudiant est réputé avoir tous les niveaux précédents du cycle, l'année
 *       précédente comprise, diminuée de ses acquis enregistrés sur les EC de ce niveau ;
 *   <li><b>redoublant</b> ({@code presumerCreditsAnterieurs}) sans acquis enregistré sur son
 *       niveau : les EC des UE obligatoires de son niveau, ouvertes à sa filière, auxquels il
 *       n'est pas inscrit cette année.
 * </ul>
 *
 * <p>Ce que Delibera sait manquer n'est jamais présumé : dettes ouvertes et EC repris cette année
 * (motif DETTE), au niveau d'où ils viennent.
 */
@Component
class PresomptionCredits {

  /**
   * Données de la délibération, chargées une fois (A1).
   *
   * @param anciens niveaux d'avant l'année précédente présumés pour tous (0040)
   * @param anciensALEntree niveaux d'avant l'année précédente, pour un étudiant qui entre dans sa
   *     filière (0042)
   * @param precedentALEntree l'année précédente existe et se présume à l'entrée d'une filière
   * @param filieresDebutant filières dont ce niveau est le premier
   */
  record Contexte(boolean actif, int creditsAnnee, int numeroNiveau, int anciens,
      int anciensALEntree, boolean precedentALEntree, boolean redoublants,
      Set<Long> filieresDebutant, Set<Long> ecsRecents, Set<Long> ecsPrecedent,
      List<MaquetteUE> maquettesNiveau) {

    static final Contexte INACTIF = new Contexte(false, 0, 0, 0, 0, false, false, Set.of(),
        Set.of(), Set.of(), List.of());
  }

  private final ReferentielService referentiel;

  PresomptionCredits(ReferentielService referentiel) {
    this.referentiel = referentiel;
  }

  /** Contexte de la délibération ; inactif si le jeu de paramètres ne prévoit aucune présomption. */
  Contexte contexte(Deliberation deliberation, Reglages reglages) {
    if (reglages == null
        || (!reglages.presumerCreditsAnterieurs() && !reglages.presumerTroncCommun())) {
      return Contexte.INACTIF;
    }
    Niveau niveau = deliberation.getNiveau();
    Long anneeId = deliberation.getAnnee().getId();
    List<Niveau> duCycle = referentiel.niveaux().stream()
        .filter(n -> Objects.equals(n.getCycle().getId(), niveau.getCycle().getId())).toList();
    int anciens = (int) duCycle.stream()
        .filter(n -> n.getNumero() < niveau.getNumero() - 1).count();
    List<MaquetteUE> maquettesNiveau = referentiel.maquettes(anneeId, niveau.getId());
    Set<Long> recents = new HashSet<>(ecs(maquettesNiveau));
    Set<Long> precedent = new HashSet<>();
    Optional<Niveau> niveauPrecedent = duCycle.stream()
        .filter(n -> n.getNumero() == niveau.getNumero() - 1).findFirst();
    niveauPrecedent.ifPresent(p -> precedent.addAll(ecs(referentiel.maquettes(anneeId,
        p.getId()))));
    recents.addAll(precedent);
    Set<Long> debutant = new HashSet<>();
    if (reglages.presumerTroncCommun()) {
      for (Filiere f : referentiel.filieres()) {
        f.getNiveaux().stream().min(Comparator.comparingInt(Niveau::getNumero))
            .filter(premier -> Objects.equals(premier.getId(), niveau.getId()))
            .ifPresent(premier -> debutant.add(f.getId()));
      }
    }
    return new Contexte(true, reglages.creditsAnnee(), niveau.getNumero(),
        reglages.presumerCreditsAnterieurs() ? anciens : 0,
        reglages.presumerTroncCommun() ? anciens : 0,
        reglages.presumerTroncCommun() && niveauPrecedent.isPresent(),
        reglages.presumerCreditsAnterieurs(), Set.copyOf(debutant), Set.copyOf(recents),
        Set.copyOf(precedent), maquettesNiveau);
  }

  /** Crédits réputés acquis d'un étudiant. */
  static CreditsReputes calculer(Contexte c, InscriptionAnnuelle ia,
      List<InscriptionPedagogique> pedagogiques, List<AcquisEC> acquis, List<Dette> dettes) {
    if (!c.actif()) {
      return CreditsReputes.AUCUN;
    }
    Map<Long, Integer> acquisParEc = new HashMap<>();
    acquis.forEach(a -> acquisParEc.putIfAbsent(a.getEc().getId(), a.getCredits()));

    // Ce qui manque, connu de Delibera : EC -> (numéro du niveau d'origine, crédits)
    Map<Long, int[]> manquants = new HashMap<>();
    for (Dette d : dettes) {
      if (d.getNiveauOrigine() != null) {
        manquants.putIfAbsent(d.getEc().getId(),
            new int[] {d.getNiveauOrigine().getNumero(), d.getCredits()});
      }
    }
    for (InscriptionPedagogique ip : pedagogiques) {
      if (ip.getMotif() == MotifInscriptionEC.DETTE) {
        Enseignement e = ip.getEnseignement();
        manquants.putIfAbsent(e.getEc().getId(),
            new int[] {e.getMaquetteUE().getNiveau().getNumero(), e.getCredits()});
      }
    }
    acquisParEc.keySet().forEach(manquants::remove);

    boolean entree = ia.getFiliere() != null
        && c.filieresDebutant().contains(ia.getFiliere().getId());

    int anterieurs = 0;
    int niveauxAnciens = Math.max(c.anciens(), entree ? c.anciensALEntree() : 0);
    if (niveauxAnciens > 0) {
      int enregistres = acquisParEc.entrySet().stream()
          .filter(e -> !c.ecsRecents().contains(e.getKey()))
          .mapToInt(Map.Entry::getValue).sum();
      int manque = manquants.values().stream()
          .filter(m -> m[0] < c.numeroNiveau() - 1).mapToInt(m -> m[1]).sum();
      anterieurs = Math.max(0, niveauxAnciens * c.creditsAnnee() - enregistres - manque);
    }

    int precedente = 0;
    if (entree && c.precedentALEntree()) {
      int enregistres = acquisParEc.entrySet().stream()
          .filter(e -> c.ecsPrecedent().contains(e.getKey()))
          .mapToInt(Map.Entry::getValue).sum();
      int manque = manquants.values().stream()
          .filter(m -> m[0] == c.numeroNiveau() - 1).mapToInt(m -> m[1]).sum();
      precedente = Math.max(0, c.creditsAnnee() - enregistres - manque);
    }

    int redoublement = 0;
    if (c.redoublants() && ia.getStatut() == StatutInscription.REDOUBLANT) {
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
    return new CreditsReputes(anterieurs, precedente, redoublement);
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
