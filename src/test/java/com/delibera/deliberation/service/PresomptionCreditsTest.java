package com.delibera.deliberation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.calcul.service.CreditsReputes;
import com.delibera.deliberation.domaine.Deliberation;
import com.delibera.importation.domaine.AcquisEC;
import com.delibera.importation.domaine.Etudiant;
import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.importation.domaine.InscriptionAnnuelle.Placement;
import com.delibera.importation.domaine.InscriptionPedagogique;
import com.delibera.importation.domaine.MotifInscriptionEC;
import com.delibera.importation.domaine.OrigineAcquis;
import com.delibera.importation.domaine.StatutInscription;
import com.delibera.importation.fixtures.ReferentielFictif;
import com.delibera.referentiel.domaine.EC;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.referentiel.service.ReferentielService;
import com.delibera.regles.domaine.CombinaisonCC;
import com.delibera.regles.domaine.ModeMoyenne;
import com.delibera.regles.domaine.ModeRattrapage;
import com.delibera.regles.domaine.Reglages;
import com.delibera.regles.domaine.TraitementAbsence;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** Crédits réputés acquis (décision 0040). EC-ALGO1 (4) et EC-PROG1 (3) forment l'ING1. */
class PresomptionCreditsTest {

  private final ReferentielFictif ref = new ReferentielFictif();
  private final AtomicLong ids = new AtomicLong(1000L);

  @Test
  void sansLeReglageRienNEstReputeAcquis() {
    PresomptionCredits presomption = new PresomptionCredits(mock(ReferentielService.class));

    PresomptionCredits.Contexte c = presomption.contexte(deliberation(ref.ing3),
        reglages(false));

    assertThat(c.actif()).isFalse();
    assertThat(PresomptionCredits.calculer(c, inscription(ref.ing1,
        StatutInscription.REDOUBLANT), List.of(), List.of())).isEqualTo(CreditsReputes.AUCUN);
  }

  @Test
  void leContexteCompteLesNiveauxDAvantLAnneePrecedente() {
    ReferentielService referentiel = mock(ReferentielService.class);
    Niveau ing4 = avecId(new Niveau("ING4", 4, "Ingénieur 4", false, ref.cycle), 14L);
    when(referentiel.niveaux()).thenReturn(List.of(ref.ing1, ref.ing2, ref.ing3, ing4));
    when(referentiel.maquettes(ref.annee.getId(), ing4.getId())).thenReturn(List.of());
    when(referentiel.maquettes(ref.annee.getId(), ref.ing3.getId()))
        .thenReturn(List.of(ref.maquetteInfo));

    PresomptionCredits.Contexte c = new PresomptionCredits(referentiel)
        .contexte(deliberation(ing4), reglages(true));

    assertThat(c.actif()).isTrue();
    assertThat(c.niveauxPresumes()).isEqualTo(2); // ING1 et ING2
    assertThat(c.ecsRecents()).containsExactlyInAnyOrder(71L, 72L);
  }

  @Test
  void lesNiveauxAnciensSontReputesAcquisMoinsCeQuiEstDejaEnregistre() {
    PresomptionCredits.Contexte c = new PresomptionCredits.Contexte(true, 60, 2,
        Set.of(ref.ecAlgo.getId()), List.of());
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.PASSANT);

    assertThat(PresomptionCredits.calculer(c, ia, List.of(), List.of()).niveauxAnterieurs())
        .isEqualTo(120);
    // Un acquis ancien enregistré (hors maquettes récentes) réduit la présomption ; un acquis
    // d'un EC récent, non
    AcquisEC ancien = acquis(ia, avecId(new EC("EC-ANC", "Ancien"), 900L), 50);
    AcquisEC recent = acquis(ia, ref.ecAlgo, 4);
    assertThat(PresomptionCredits.calculer(c, ia, List.of(), List.of(ancien, recent)))
        .isEqualTo(new CreditsReputes(70, 0));
  }

  @Test
  void unRedoublantEstReputeAvoirAcquisLesEcNonRepris() {
    PresomptionCredits.Contexte c = new PresomptionCredits.Contexte(true, 60, 0, Set.of(),
        List.of(ref.maquetteInfo));
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.REDOUBLANT);
    InscriptionPedagogique repriseAlgo = avecId(new InscriptionPedagogique(ia,
        ref.maquetteInfo.getEnseignements().get(0), MotifInscriptionEC.NORMAL, null),
        ids.incrementAndGet());

    // Inscrit à EC-ALGO1 seulement : EC-PROG1 (3 crédits) est réputé acquis
    assertThat(PresomptionCredits.calculer(c, ia, List.of(repriseAlgo), List.of()))
        .isEqualTo(new CreditsReputes(0, 3));
  }

  @Test
  void lesAcquisEnregistresDuNiveauPriventLeRedoublantDePresomption() {
    PresomptionCredits.Contexte c = new PresomptionCredits.Contexte(true, 60, 0, Set.of(),
        List.of(ref.maquetteInfo));
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.REDOUBLANT);

    assertThat(PresomptionCredits.calculer(c, ia, List.of(),
        List.of(acquis(ia, ref.ecProg, 3))).total()).isZero();
  }

  @Test
  void unNouveauNEstPasTraiteCommeRedoublant() {
    PresomptionCredits.Contexte c = new PresomptionCredits.Contexte(true, 60, 0, Set.of(),
        List.of(ref.maquetteInfo));

    assertThat(PresomptionCredits.calculer(c, inscription(ref.ing1,
        StatutInscription.NOUVEAU), List.of(), List.of()).total()).isZero();
  }

  private Deliberation deliberation(Niveau niveau) {
    Deliberation d = mock(Deliberation.class);
    when(d.getNiveau()).thenReturn(niveau);
    when(d.getAnnee()).thenReturn(ref.annee);
    return d;
  }

  private InscriptionAnnuelle inscription(Niveau niveau, StatutInscription statut) {
    Etudiant etudiant = avecId(new Etudiant("ETU-" + ids.incrementAndGet(), "Test", "Fictif",
        null), ids.incrementAndGet());
    return avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, ref.tc, null, null), statut, null, null), ids.incrementAndGet());
  }

  private AcquisEC acquis(InscriptionAnnuelle ia, EC ec, int credits) {
    return new AcquisEC(ia.getEtudiant(), ec, ref.annee, credits,
        OrigineAcquis.IMPORT_HISTORIQUE, LocalDate.of(2026, 7, 31), null);
  }

  private static Reglages reglages(boolean presumer) {
    return new Reglages(60, new BigDecimal("10"), new BigDecimal("7"), true,
        ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE,
        TraitementAbsence.ZERO, 15, 3, presumer);
  }
}
