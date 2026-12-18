package com.delibera.importation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.importation.repository.ImportFichierRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Purge des aperçus non validés au bout de 24 heures (décision 0009). */
class PurgeImportsTest {

  @Test
  void laPurgeSupprimeLesImportsEnAttenteDePlusDeVingtQuatreHeures() {
    // Étant donné deux imports en attente expirés
    ImportFichierRepository imports = mock(ImportFichierRepository.class);
    when(imports.purgerEnAttente(any())).thenReturn(2);
    PurgeImports purge = new PurgeImports(imports,
        new TransactionTemplate(mock(PlatformTransactionManager.class)),
        Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC));

    // Quand la purge passe
    int supprimes = purge.purger();

    // Alors elle supprime les imports téléversés avant la veille à la même heure
    assertThat(supprimes).isEqualTo(2);
    verify(imports).purgerEnAttente(LocalDateTime.of(2026, 12, 17, 10, 0));
  }
}
