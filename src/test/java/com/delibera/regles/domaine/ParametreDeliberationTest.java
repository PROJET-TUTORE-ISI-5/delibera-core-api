package com.delibera.regles.domaine;

import static com.delibera.regles.fixtures.ReferentielFictif.avecId;
import static com.delibera.regles.fixtures.ReferentielFictif.reglages;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.referentiel.domaine.Cycle;
import com.delibera.referentiel.domaine.Niveau;
import com.delibera.regles.fixtures.ReferentielFictif;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Jeux de paramètres (CU13) et algorithme A2 (SPEC, sections 7, 8 et 13). */
class ParametreDeliberationTest {

  private static final LocalDateTime MAINTENANT = LocalDateTime.of(2026, 9, 20, 8, 0);

  private final ReferentielFictif ref = new ReferentielFictif();

  @Test
  void uneNoteEliminatoireEgaleOuSuperieureALaNoteDeValidationEstRefusee() {
    assertThatThrownBy(() -> reglages("10", "10"))
        .extracting("code").isEqualTo(Reglages.NOTE_ELIMINATOIRE_INVALIDE);
    assertThatThrownBy(() -> reglages("10", "12"))
        .extracting("code").isEqualTo(Reglages.NOTE_ELIMINATOIRE_INVALIDE);
    assertThat(reglages("10", "7").noteEliminatoire()).isEqualByComparingTo("7");
  }

  @Test
  void laCibleCorrespondALaPortee() {
    assertThatThrownBy(() -> jeu(PorteeParametres.CYCLE, null, null))
        .extracting("code").isEqualTo(ParametreDeliberation.PORTEE_INVALIDE);
    assertThatThrownBy(() -> jeu(PorteeParametres.ECOLE, ref.ing, null))
        .extracting("code").isEqualTo(ParametreDeliberation.PORTEE_INVALIDE);
    assertThatThrownBy(() -> jeu(PorteeParametres.NIVEAU, ref.ing, ref.ing3))
        .extracting("code").isEqualTo(ParametreDeliberation.PORTEE_INVALIDE);

    assertThat(jeu(PorteeParametres.NIVEAU, null, ref.ing5).getPortee())
        .isEqualTo(PorteeParametres.NIVEAU);
    assertThat(jeu(PorteeParametres.CYCLE, ref.ing, null).getPrecision()).isEqualTo(2);
  }

  @Test
  void leJeuDuNiveauLEmporteSurCeluiDuCycleQuiLEmporteSurCeluiDeLEcole() {
    // Étant donné trois jeux actifs : école, cycle Ingénieur, niveau Ing 5
    ParametreDeliberation ecole = avecId(jeu(PorteeParametres.ECOLE, null, null), 1L);
    ParametreDeliberation cycle = avecId(jeu(PorteeParametres.CYCLE, ref.ing, null), 2L);
    ParametreDeliberation ing5 = avecId(jeu(PorteeParametres.NIVEAU, null, ref.ing5), 3L);
    List<ParametreDeliberation> actifs = List.of(ecole, cycle, ing5);

    // Alors Ing 5 a son jeu, Ing 3 celui du cycle, L1 celui de l'école
    assertThat(ParametreDeliberation.plusPrecis(actifs, ref.ing5)).contains(ing5);
    assertThat(ParametreDeliberation.plusPrecis(actifs, ref.ing3)).contains(cycle);
    assertThat(ParametreDeliberation.plusPrecis(actifs, ref.l1)).contains(ecole);
    // Et sans jeu de l'école, L1 n'a aucun paramètre
    assertThat(ParametreDeliberation.plusPrecis(List.of(cycle, ing5), ref.l1)).isEmpty();
  }

  @Test
  void unJeuActifNonFigeSeModifieEtUnJeuArchiveNon() {
    ParametreDeliberation jeu = jeu(PorteeParametres.ECOLE, null, null);
    jeu.activer(MAINTENANT);
    assertThat(jeu.estModifiable(false)).isTrue();
    assertThat(jeu.estModifiable(true)).isFalse();
    assertThatThrownBy(() -> jeu.modifier(reglages("12", "5"), true))
        .extracting("code").isEqualTo(ParametreDeliberation.PARAMETRES_NON_MODIFIABLES);

    jeu.modifier(reglages("12", "5"), false);
    assertThat(jeu.getReglages().noteValidation()).isEqualByComparingTo("12");
    assertThatThrownBy(() -> jeu.activer(MAINTENANT))
        .extracting("code").isEqualTo(ParametreDeliberation.PARAMETRES_NON_ACTIVABLES);

    jeu.archiver();
    assertThatThrownBy(() -> jeu.modifier(reglages("12", "5"), false))
        .extracting("code").isEqualTo(ParametreDeliberation.PARAMETRES_NON_MODIFIABLES);
  }

  @Test
  void uneNouvelleVersionGardeLAnneeEtLaPortee() {
    ParametreDeliberation v1 = jeu(PorteeParametres.CYCLE, ref.ing, null);
    v1.activer(MAINTENANT);

    ParametreDeliberation v2 = v1.nouvelleVersion(2, reglages("10", "6"));

    assertThat(v2.getVersion()).isEqualTo(2);
    assertThat(v2.getStatut()).isEqualTo(StatutVersion.BROUILLON);
    assertThat(v2.memePortee(v1)).isTrue();
    assertThat(v2.getAnnee()).isSameAs(ref.annee);
    assertThat(v2.getNoteEliminatoire()).isEqualByComparingTo("6");
    assertThat(v2.getCreditsAnnee()).isEqualTo(60);
    assertThat(v2.isCapitalisationEC()).isTrue();
    assertThat(v2.getModeRattrapage()).isEqualTo(ModeRattrapage.REMPLACE_SN);
    assertThat(v2.getModeMoyenne()).isEqualTo(ModeMoyenne.PONDEREE_PAR_CREDITS);
    assertThat(v2.getCombinaisonCC()).isEqualTo(CombinaisonCC.MOYENNE);
    assertThat(v2.getTraitementAbsence()).isEqualTo(TraitementAbsence.ZERO);
    assertThat(v2.getDelaiReclamationJours()).isEqualTo(7);
    assertThat(v2.getHistoriqueAnnees()).isEqualTo(3);
    assertThat(v2.getCycle()).isSameAs(ref.ing);
    assertThat(v2.getNiveau()).isNull();
  }

  private ParametreDeliberation jeu(PorteeParametres portee,
      Cycle cycle, Niveau niveau) {
    return new ParametreDeliberation(ref.annee, portee, cycle, niveau, reglages("10", "7"));
  }
}
