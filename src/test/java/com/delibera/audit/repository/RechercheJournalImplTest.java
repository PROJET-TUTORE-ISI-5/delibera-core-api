package com.delibera.audit.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Échappement du texte libre (CU11). */
class RechercheJournalImplTest {

  @Test
  void lesJokersSaisisSontCherchesTelsQuels() {
    assertThat(RechercheJournalImpl.echapper("100% a_b\\c")).isEqualTo("100\\% a\\_b\\\\c");
  }
}
