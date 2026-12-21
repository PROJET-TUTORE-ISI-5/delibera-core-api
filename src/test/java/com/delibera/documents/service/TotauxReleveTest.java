package com.delibera.documents.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.deliberation.service.DonneesReleve;
import com.delibera.deliberation.service.DonneesReleve.ResultatUE;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Sous-totaux du relevé (décision 0027) : sommes des crédits, moyenne pondérée. */
class TotauxReleveTest {

  @Test
  void laMoyenneEstPondereeParLesCreditsSansLesUESansMoyenne() {
    List<DonneesReleve.UE> s1 = List.of(
        ue("UE-1", 6, 6, "12.00", ResultatUE.VALIDEE),
        ue("UE-2", 4, 1, "8.50", ResultatUE.PARTIELLE),
        ue("UE-3", 2, 0, null, ResultatUE.INCOMPLETE));
    List<DonneesReleve.UE> s2 = List.of(ue("UE-4", 5, 0, "7.00", ResultatUE.NON_VALIDEE));

    TotauxReleve premier = TotauxReleve.de(s1);
    assertThat(premier.creditsAcquis()).isEqualTo(7);
    assertThat(premier.credits()).isEqualTo(12);
    // (12 × 6 + 8,5 × 4) / 10 = 10,6
    assertThat(premier.moyenne()).isEqualByComparingTo("10.60");
    TotauxReleve annee = TotauxReleve.annee(List.of(new DonneesReleve.Semestre("S1", 1, s1),
        new DonneesReleve.Semestre("S2", 2, s2)));
    assertThat(annee.credits()).isEqualTo(17);
    // (72 + 34 + 35) / 15 = 9,4
    assertThat(annee.moyenne()).isEqualByComparingTo("9.40");
    assertThat(TotauxReleve.de(List.of(ue("UE-3", 2, 0, null, ResultatUE.INCOMPLETE)))
        .moyenne()).isNull();
  }

  private static DonneesReleve.UE ue(String code, int credits, int acquis, String moyenne,
      ResultatUE resultat) {
    return new DonneesReleve.UE(code, "UE " + code, credits, acquis,
        moyenne == null ? null : new BigDecimal(moyenne), resultat);
  }
}
