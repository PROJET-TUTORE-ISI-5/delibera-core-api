package com.delibera.calcul.service;

import com.delibera.calcul.domaine.Arrondi;
import com.delibera.calcul.domaine.Dette;
import com.delibera.calcul.domaine.ResultatEC;
import com.delibera.calcul.domaine.ResultatUE;
import com.delibera.calcul.domaine.SituationAcademique;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.Note;
import com.delibera.referentiel.domaine.Enseignement;
import com.delibera.referentiel.domaine.MaquetteUE;
import com.delibera.referentiel.domaine.NatureEvaluation;
import com.delibera.referentiel.domaine.TypeEvaluation;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.TraitementAbsence;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Implémentation de {@link CalculService}. Sans état ni dépôt. */
@Service
class CalculServiceImpl implements CalculService {

  @Override
  public SituationAcademique calculerSituation(DossierEtudiant dossier, Reglages p,
      boolean avecRattrapage) {
    InscriptionAnnuelle ia = dossier.inscription();
    // Résultats des EC, regroupés par UE dans l'ordre des inscriptions
    Map<Long, List<ResultatEC>> parUe = new LinkedHashMap<>();
    Map<Long, MaquetteUE> maquettes = new LinkedHashMap<>();
    for (InscriptionPedagogique ip : dossier.pedagogiques()) {
      MaquetteUE m = ip.getEnseignement().getMaquetteUE();
      maquettes.putIfAbsent(m.getId(), m);
      parUe.computeIfAbsent(m.getId(), id -> new ArrayList<>()).add(calculerNoteEC(ip,
          dossier.notesDe(ip), dossier.notesRelevees().get(ip.getId()), p, avecRattrapage));
    }
    List<ResultatUE> resultatsUE = new ArrayList<>();
    parUe.forEach((id, ecs) -> {
      MaquetteUE m = maquettes.get(id);
      resultatsUE.add(calculerResultatUE(m, ecs, p, suitToute(m, ecs)));
    });

    // Crédits et dettes : un EC déjà acquis n'est jamais crédité une seconde fois (T10)
    Set<Long> acquis = new HashSet<>();
    int creditsAcquisAnterieurs = 0;
    for (AcquisEC a : dossier.acquis()) {
      if (acquis.add(a.getEc().getId())) {
        creditsAcquisAnterieurs += a.getCredits();
      }
    }
    int creditsAnnuels = 0;
    int nouveaux = 0;
    Set<Long> ecsDeLAnnee = new HashSet<>();
    List<Dette> dettes = new ArrayList<>();
    for (ResultatUE ue : resultatsUE) {
      for (ResultatEC rec : ue.getResultatsEC()) {
        ecsDeLAnnee.add(rec.getEc().getId());
        if (acquis.contains(rec.getEc().getId())) {
          continue;
        }
        if (rec.getCreditsAcquis() > 0) {
          nouveaux += rec.getCreditsAcquis();
          // Une dette reprise et validée ne compte qu'au cumul (décision 0013)
          if (Objects.equals(rec.getNiveau().getId(), ia.getNiveau().getId())) {
            creditsAnnuels += rec.getCreditsAcquis();
          }
        } else {
          dettes.add(new Dette(rec.getEc(), rec.getCredits(), rec.getNiveau(),
              ia.getAnneeAcademique()));
        }
      }
    }
    // Dettes antérieures non reprises cette année et toujours dues : reportées
    for (Dette ancienne : dossier.dettesAnterieures()) {
      Long ec = ancienne.getEc().getId();
      if (!acquis.contains(ec) && !ecsDeLAnnee.contains(ec)) {
        dettes.add(ancienne.reporter());
      }
    }
    // Crédits réputés acquis (décision 0040) : au cumul seulement, jamais aux crédits annuels
    int reputes = dossier.reputes().total();
    return new SituationAcademique(ia, resultatsUE, dettes, creditsAnnuels,
        creditsAcquisAnterieurs + nouveaux + reputes, reputes, moyenne(resultatsUE, ia));
  }

  @Override
  public void completerSessionNormale(SituationAcademique s, DossierEtudiant dossier,
      Reglages p) {
    Set<Long> auRattrapage = new HashSet<>();
    for (InscriptionPedagogique ip : dossier.pedagogiques()) {
      boolean rattrapage = dossier.notesDe(ip).stream()
          .anyMatch(n -> nature(n) == NatureEvaluation.RAT
              && !valeurPourCalcul(n, p).estDispense());
      if (rattrapage) {
        auRattrapage.add(ip.getEnseignement().getMaquetteUE().getId());
      }
    }
    // Sans note de rattrapage retenue, la session normale donne la même situation
    s.retenirSessionNormale(auRattrapage.isEmpty() ? s : calculerSituation(dossier, p, false),
        auRattrapage);
  }

  @Override
  public ResultatEC calculerNoteEC(InscriptionPedagogique ip, List<Note> notes,
      BigDecimal noteRelevee, Reglages p, boolean avecRattrapage) {
    Optional<Valeur> rat = Optional.empty();
    if (avecRattrapage) {
      rat = notes.stream().filter(n -> nature(n) == NatureEvaluation.RAT).findFirst()
          .map(n -> valeurPourCalcul(n, p)).filter(v -> !v.estDispense());
    }
    if (rat.isPresent() && rat.get().estIncomplet()) {
      return ResultatEC.incomplet(ip, p);
    }
    Enseignement enseignement = ip.getEnseignement();
    BigDecimal somme = BigDecimal.ZERO;
    BigDecimal poids = BigDecimal.ZERO;
    for (TypeEvaluation t : enseignement.getTypesEvaluation()) {
      if (t.estRattrapage()) {
        continue;
      }
      BigDecimal part;
      if (t.getNature() == NatureEvaluation.SN && rat.isPresent()
          && p.modeRattrapage() == ModeRattrapage.REMPLACE_SN) {
        // La note RAT remplace la SN dans tous les cas, même plus basse
        part = rat.get().note();
      } else {
        List<Valeur> valeurs = notes.stream()
            .filter(n -> Objects.equals(n.getEvaluation().getTypeEvaluation().getId(), t.getId()))
            .map(n -> valeurPourCalcul(n, p)).toList();
        if (valeurs.isEmpty() || valeurs.stream().anyMatch(Valeur::estIncomplet)) {
          // Note manquante, absence non évaluée ou justifiée : l'EC est incomplet
          return ResultatEC.incomplet(ip, p);
        }
        List<BigDecimal> retenues = valeurs.stream().filter(v -> !v.estDispense())
            .map(Valeur::note).toList();
        if (retenues.isEmpty()) {
          continue; // type entièrement dispensé : son poids est redistribué
        }
        part = t.getNature() == NatureEvaluation.CC
            && p.combinaisonCC() == CombinaisonCC.MEILLEURE_NOTE
            ? retenues.stream().max(BigDecimal::compareTo).orElseThrow()
            : moyenneSimple(retenues);
        if (t.getNature() == NatureEvaluation.SN && rat.isPresent()) {
          part = part.max(rat.get().note()); // mode MEILLEURE_NOTE
        }
      }
      somme = somme.add(part.multiply(t.getPourcentage()));
      poids = poids.add(t.getPourcentage());
    }
    if (poids.signum() == 0) {
      // Toutes les évaluations dispensées : aucune note à calculer (décision 0015)
      return ResultatEC.incomplet(ip, p);
    }
    return ResultatEC.note(ip, Arrondi.final2(Arrondi.diviser(somme, poids)), noteRelevee, p);
  }

  @Override
  public ResultatUE calculerResultatUE(MaquetteUE m, List<ResultatEC> ecs, Reglages p,
      boolean complete) {
    return new ResultatUE(m, ecs, complete, p);
  }

  /** L'étudiant suit tous les enseignements de l'UE. */
  private static boolean suitToute(MaquetteUE m, List<ResultatEC> ecs) {
    Set<Long> suivis = new HashSet<>();
    ecs.forEach(e -> suivis.add(e.getEnseignement().getId()));
    return m.getEnseignements().stream().allMatch(e -> suivis.contains(e.getId()));
  }

  /**
   * Moyenne annuelle : moyenne des UE du niveau de l'étudiant pondérée par leurs crédits ; nulle
   * si une UE est incomplète ; les UE de dettes reprises n'y comptent pas (décision 0015).
   */
  private static BigDecimal moyenne(List<ResultatUE> resultats, InscriptionAnnuelle ia) {
    List<ResultatUE> duNiveau = resultats.stream()
        .filter(r -> Objects.equals(r.getMaquetteUE().getNiveau().getId(),
            ia.getNiveau().getId()))
        .toList();
    if (duNiveau.isEmpty() || duNiveau.stream().anyMatch(r -> r.getMoyenne() == null)) {
      return null;
    }
    BigDecimal somme = BigDecimal.ZERO;
    BigDecimal poids = BigDecimal.ZERO;
    for (ResultatUE r : duNiveau) {
      BigDecimal credits = BigDecimal.valueOf(r.getCredits());
      somme = somme.add(r.getMoyenne().multiply(credits));
      poids = poids.add(credits);
    }
    return poids.signum() == 0 ? null : Arrondi.final2(Arrondi.diviser(somme, poids));
  }

  private static BigDecimal moyenneSimple(List<BigDecimal> valeurs) {
    BigDecimal somme = valeurs.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    return Arrondi.diviser(somme, BigDecimal.valueOf(valeurs.size()));
  }

  private static NatureEvaluation nature(Note n) {
    return n.getEvaluation().getTypeEvaluation().getNature();
  }

  /** Valeur d'une note pour le calcul (A3, décision 0013). */
  private static Valeur valeurPourCalcul(Note n, Reglages p) {
    return switch (n.getStatut()) {
      case PRESENT -> Valeur.de(n.getValeur());
      case ABSENT -> p.traitementAbsence() == TraitementAbsence.ZERO
          ? Valeur.de(BigDecimal.ZERO) : Valeur.INCOMPLET;
      case ABSENT_JUSTIFIE -> Valeur.INCOMPLET;
      case FRAUDE -> Valeur.de(BigDecimal.ZERO);
      case DISPENSE -> Valeur.DISPENSE;
    };
  }

  /** Note utilisable, ou évaluation sans note : incomplète ou dispensée. */
  private record Valeur(BigDecimal note, Etat etat) {
    static final Valeur INCOMPLET = new Valeur(null, Etat.INCOMPLET);
    static final Valeur DISPENSE = new Valeur(null, Etat.DISPENSE);

    static Valeur de(BigDecimal note) {
      return new Valeur(Objects.requireNonNull(note, "note"), Etat.NOTE);
    }

    boolean estIncomplet() {
      return etat == Etat.INCOMPLET;
    }

    boolean estDispense() {
      return etat == Etat.DISPENSE;
    }
  }

  private enum Etat { NOTE, INCOMPLET, DISPENSE }
}
