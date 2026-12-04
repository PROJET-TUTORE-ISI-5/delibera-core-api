package com.delibera.securite.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AffectationRoleTest {

  private static final LocalDate DEBUT = LocalDate.of(2026, 9, 1);
  private static final LocalDate FIN = LocalDate.of(2027, 8, 31);
  private final Utilisateur paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", 7L);
  private final Role auditeur =
      Role.predefini("AUDITEUR", "Auditeur", RoleTest.DOSSIER_CONSULTER);

  private AffectationRole affecter(TypePerimetre type, Long perimetre) {
    return paul.affecter(auditeur, type, perimetre, DEBUT, FIN);
  }

  @Test
  void laPeriodeDeValiditeComprendSesBornes() {
    AffectationRole affectation = affecter(TypePerimetre.ECOLE, null);

    assertThat(affectation.estValide(DEBUT)).isTrue();
    assertThat(affectation.estValide(FIN)).isTrue();
    assertThat(affectation.estValide(DEBUT.minusDays(1))).isFalse();
    assertThat(affectation.estValide(FIN.plusDays(1))).isFalse();
  }

  @Test
  void sansDateDeFinLAffectationNExpirePas() {
    AffectationRole affectation =
        paul.affecter(auditeur, TypePerimetre.ECOLE, null, DEBUT, null);

    assertThat(affectation.estValide(LocalDate.of(2040, 1, 1))).isTrue();
  }

  @Test
  void lEcoleCouvreToutesLesCibles() {
    assertThat(affecter(TypePerimetre.ECOLE, null).couvre(Cible.niveau(7L, 3L, 12L))).isTrue();
    assertThat(affecter(TypePerimetre.ECOLE, null).couvre(Cible.ecole(7L))).isTrue();
  }

  @Test
  void unCycleCouvreSesNiveauxMaisPasLesAutresCycles() {
    AffectationRole cycle = affecter(TypePerimetre.CYCLE, 3L);

    assertThat(cycle.couvre(Cible.cycle(7L, 3L))).isTrue();
    assertThat(cycle.couvre(Cible.niveau(7L, 3L, 12L))).isTrue();
    assertThat(cycle.couvre(Cible.cycle(7L, 4L))).isFalse();
    assertThat(cycle.couvre(Cible.ecole(7L))).isFalse();
  }

  @Test
  void unNiveauNeCouvreQueLuiMeme() {
    AffectationRole niveau = affecter(TypePerimetre.NIVEAU, 12L);

    assertThat(niveau.couvre(Cible.niveau(7L, 3L, 12L))).isTrue();
    assertThat(niveau.couvre(Cible.deliberation(7L, 3L, 12L, 40L))).isTrue();
    assertThat(niveau.couvre(Cible.niveau(7L, 3L, 13L))).isFalse();
    assertThat(niveau.couvre(Cible.cycle(7L, 3L))).isFalse();
  }

  @Test
  void lePerimetreDoitCorrespondreAuType() {
    assertThatThrownBy(() -> affecter(TypePerimetre.ECOLE, 3L))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> affecter(TypePerimetre.CYCLE, null))
        .isInstanceOf(RegleMetierException.class);
  }

  @Test
  void laFinNePrecedePasLeDebut() {
    assertThatThrownBy(() -> paul.affecter(auditeur, TypePerimetre.ECOLE, null, FIN, DEBUT))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> paul.affecter(auditeur, TypePerimetre.ECOLE, null, null, null))
        .isInstanceOf(RegleMetierException.class);
  }
}
