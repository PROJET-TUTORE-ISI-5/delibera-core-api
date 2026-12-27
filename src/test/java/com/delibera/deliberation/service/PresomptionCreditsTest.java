package com.delibera.deliberation.service;

import static com.delibera.importation.fixtures.ReferentielFictif.avecId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.calcul.domaine.Dette;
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
import com.delibera.referentiel.domaine.Filiere;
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

/** Crédits réputés acquis (décisions 0040 et 0042). EC-ALGO1 (4) et EC-PROG1 (3) forment l'ING1. */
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
        StatutInscription.REDOUBLANT), List.of(), List.of(), List.of())).isEqualTo(CreditsReputes.AUCUN);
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
    assertThat(c.anciens()).isEqualTo(2); // ING1 et ING2
    assertThat(c.precedentALEntree()).isFalse();
    assertThat(c.ecsRecents()).containsExactlyInAnyOrder(71L, 72L);
  }

  @Test
  void leContexteRepereLesFilieresQuiCommencentAuNiveau() {
    ReferentielService referentiel = mock(ReferentielService.class);
    when(referentiel.niveaux()).thenReturn(List.of(ref.ing1, ref.ing2, ref.ing3));
    when(referentiel.filieres()).thenReturn(List.of(ref.tc, ref.isi));
    when(referentiel.maquettes(ref.annee.getId(), ref.ing3.getId())).thenReturn(List.of());
    when(referentiel.maquettes(ref.annee.getId(), ref.ing2.getId())).thenReturn(List.of());

    PresomptionCredits.Contexte c = new PresomptionCredits(referentiel)
        .contexte(deliberation(ref.ing3), reglages(false, true));

    assertThat(c.actif()).isTrue();
    assertThat(c.filieresDebutant()).containsExactly(ref.isi.getId());
    assertThat(c.anciens()).isZero();
    assertThat(c.anciensALEntree()).isEqualTo(1);
    assertThat(c.precedentALEntree()).isTrue();
    assertThat(c.redoublants()).isFalse();
  }

  @Test
  void lesNiveauxAnciensSontReputesAcquisMoinsCeQuiEstDejaEnregistre() {
    PresomptionCredits.Contexte c = contexte(3, 2, 0, false, true, Set.of(),
        Set.of(ref.ecAlgo.getId()), Set.of(), List.of());
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.PASSANT);

    assertThat(PresomptionCredits.calculer(c, ia, List.of(), List.of(), List.of()).niveauxAnterieurs())
        .isEqualTo(120);
    // Un acquis ancien enregistré (hors maquettes récentes) réduit la présomption ; un acquis
    // d'un EC récent, non
    AcquisEC ancien = acquis(ia, avecId(new EC("EC-ANC", "Ancien"), 900L), 50);
    AcquisEC recent = acquis(ia, ref.ecAlgo, 4);
    assertThat(PresomptionCredits.calculer(c, ia, List.of(), List.of(ancien, recent), List.of()))
        .isEqualTo(new CreditsReputes(70, 0, 0));
  }

  @Test
  void unRedoublantEstReputeAvoirAcquisLesEcNonRepris() {
    PresomptionCredits.Contexte c = contexte(1, 0, 0, false, true, Set.of(), Set.of(),
        Set.of(), List.of(ref.maquetteInfo));
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.REDOUBLANT);
    InscriptionPedagogique repriseAlgo = avecId(new InscriptionPedagogique(ia,
        ref.maquetteInfo.getEnseignements().get(0), MotifInscriptionEC.NORMAL, null),
        ids.incrementAndGet());

    // Inscrit à EC-ALGO1 seulement : EC-PROG1 (3 crédits) est réputé acquis
    assertThat(PresomptionCredits.calculer(c, ia, List.of(repriseAlgo), List.of(), List.of()))
        .isEqualTo(new CreditsReputes(0, 0, 3));
  }

  @Test
  void lesAcquisEnregistresDuNiveauPriventLeRedoublantDePresomption() {
    PresomptionCredits.Contexte c = contexte(1, 0, 0, false, true, Set.of(), Set.of(),
        Set.of(), List.of(ref.maquetteInfo));
    InscriptionAnnuelle ia = inscription(ref.ing1, StatutInscription.REDOUBLANT);

    assertThat(PresomptionCredits.calculer(c, ia, List.of(),
        List.of(acquis(ia, ref.ecProg, 3)), List.of()).total()).isZero();
  }

  @Test
  void unNouveauNEstPasTraiteCommeRedoublant() {
    PresomptionCredits.Contexte c = contexte(1, 0, 0, false, true, Set.of(), Set.of(),
        Set.of(), List.of(ref.maquetteInfo));

    assertThat(PresomptionCredits.calculer(c, inscription(ref.ing1,
        StatutInscription.NOUVEAU), List.of(), List.of(), List.of()).total()).isZero();
  }

  @Test
  void aLEntreeDeSaFiliereLEtudiantEstReputeAvoirToutLeTroncCommun() {
    // ING3 ISI : ISI commence en ING3 ; ING1 (ancien) et ING2 (année précédente) présumés
    PresomptionCredits.Contexte c = contexte(3, 0, 1, true, false, Set.of(ref.isi.getId()),
        Set.of(), Set.of(), List.of());
    InscriptionAnnuelle isi = inscription(ref.ing3, ref.isi, StatutInscription.PASSANT);

    assertThat(PresomptionCredits.calculer(c, isi, List.of(), List.of(), List.of()))
        .isEqualTo(new CreditsReputes(60, 60, 0));
    // Un étudiant d'une filière qui ne commence pas à ce niveau n'en profite pas
    Filiere autre = avecId(new Filiere("GC", "Génie civil", ref.cycle, List.of(ref.ing3)), 24L);
    InscriptionAnnuelle gc = inscription(ref.ing3, autre, StatutInscription.PASSANT);
    assertThat(PresomptionCredits.calculer(c, gc, List.of(), List.of(), List.of()).total())
        .isZero();
  }

  @Test
  void ceQuiManqueAuTroncCommunNEstPasPresume() {
    PresomptionCredits.Contexte c = contexte(3, 0, 1, true, false, Set.of(ref.isi.getId()),
        Set.of(), Set.of(), List.of());
    InscriptionAnnuelle ia = inscription(ref.ing3, ref.isi, StatutInscription.PASSANT);
    // Reprise d'EC-ALGO1 (ING1, 4 crédits) et dette ouverte de 5 crédits sur ING2
    InscriptionPedagogique reprise = avecId(new InscriptionPedagogique(ia,
        ref.maquetteInfo.getEnseignements().get(0), MotifInscriptionEC.DETTE, null),
        ids.incrementAndGet());
    Dette detteIng2 = new Dette(avecId(new EC("EC-ING2", "EC d'ING2"), 901L), 5, ref.ing2,
        ref.annee);

    assertThat(PresomptionCredits.calculer(c, ia, List.of(reprise), List.of(),
        List.of(detteIng2))).isEqualTo(new CreditsReputes(56, 55, 0));
  }

  private static PresomptionCredits.Contexte contexte(int numeroNiveau, int anciens,
      int anciensALEntree, boolean precedentALEntree, boolean redoublants,
      Set<Long> filieresDebutant, Set<Long> ecsRecents, Set<Long> ecsPrecedent,
      List<com.delibera.referentiel.domaine.MaquetteUE> maquettes) {
    return new PresomptionCredits.Contexte(true, 60, numeroNiveau, anciens, anciensALEntree,
        precedentALEntree, redoublants, filieresDebutant, ecsRecents, ecsPrecedent, maquettes);
  }

  private Deliberation deliberation(Niveau niveau) {
    Deliberation d = mock(Deliberation.class);
    when(d.getNiveau()).thenReturn(niveau);
    when(d.getAnnee()).thenReturn(ref.annee);
    return d;
  }

  private InscriptionAnnuelle inscription(Niveau niveau, StatutInscription statut) {
    return inscription(niveau, ref.tc, statut);
  }

  private InscriptionAnnuelle inscription(Niveau niveau, Filiere filiere,
      StatutInscription statut) {
    Etudiant etudiant = avecId(new Etudiant("ETU-" + ids.incrementAndGet(), "Test", "Fictif",
        null), ids.incrementAndGet());
    return avecId(new InscriptionAnnuelle(etudiant, ref.annee,
        new Placement(niveau, filiere, null, null), statut, null, null), ids.incrementAndGet());
  }

  private AcquisEC acquis(InscriptionAnnuelle ia, EC ec, int credits) {
    return new AcquisEC(ia.getEtudiant(), ec, ref.annee, credits,
        OrigineAcquis.IMPORT_HISTORIQUE, LocalDate.of(2026, 7, 31), null);
  }

  private static Reglages reglages(boolean presumer) {
    return reglages(presumer, false);
  }

  private static Reglages reglages(boolean presumer, boolean troncCommun) {
    return new Reglages(60, new BigDecimal("10"), new BigDecimal("7"), true,
        ModeRattrapage.REMPLACE_SN, ModeMoyenne.PONDEREE_PAR_CREDITS, CombinaisonCC.MOYENNE,
        TraitementAbsence.ZERO, 15, 3, presumer, troncCommun);
  }
}
