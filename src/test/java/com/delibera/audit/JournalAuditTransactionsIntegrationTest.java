package com.delibera.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.TestcontainersConfiguration;
import com.delibera.audit.service.AuditService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Écriture du journal sur PostgreSQL (SPEC, section 11) : non-effaçabilité par déclencheur (V2),
 * même transaction que la modification, transaction séparée pour les refus. Sans
 * {@code @Transactional} : les entrées sont validées, et restent (le journal ne s'efface pas) ;
 * chaque test utilise ses propres codes d'action.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class JournalAuditTransactionsIntegrationTest {

  @Autowired
  private AuditService audit;
  @Autowired
  private JdbcTemplate jdbc;
  @Autowired
  private PlatformTransactionManager transactions;

  @Test
  void aucuneEntreeNeSeModifieNiNeSeSupprimeMemeEnSqlDirect() {
    // Étant donné une entrée validée
    String action = unique("TEST_EFFACEMENT");
    new TransactionTemplate(transactions).executeWithoutResult(
        t -> audit.journaliser(action, "Test", 1L, null, "avant"));
    Long id = jdbc.queryForObject("select id from journal_audit where action = ?", Long.class,
        action);

    // Alors UPDATE, DELETE et TRUNCATE échouent, chacun dans une transaction annulée
    for (String sql : new String[] {
        "update journal_audit set resume = 'falsifié' where id = " + id,
        "delete from journal_audit where id = " + id,
        "truncate journal_audit"}) {
      assertThatThrownBy(() -> annule(() -> jdbc.execute(sql)))
          .isInstanceOf(DataAccessException.class)
          .rootCause().hasMessageContaining("non effaçable");
    }
    assertThat(compter(action)).isEqualTo(1);
    assertThat(jdbc.queryForObject("select nouvelle_valeur from journal_audit where id = ?",
        String.class, id)).isEqualTo("\"avant\"");
  }

  @Test
  void uneModificationAnnuleeNeLaissePasDEntree() {
    String action = unique("TEST_ANNULEE");

    annule(() -> audit.journaliser(action, "Test", 1L, null, null));

    assertThat(compter(action)).isZero();
  }

  @Test
  void uneEntreeHorsTransactionResteApresLAnnulationDeLAppelant() {
    String action = unique("TEST_HORS_TRANSACTION");

    annule(() -> audit.journaliserHorsTransaction(action, "Test", 1L, null, null, null, null,
        null));

    assertThat(compter(action)).isEqualTo(1);
  }

  private void annule(Runnable action) {
    new TransactionTemplate(transactions).executeWithoutResult(statut -> {
      statut.setRollbackOnly();
      action.run();
    });
  }

  private int compter(String action) {
    return jdbc.queryForObject("select count(*) from journal_audit where action = ?",
        Integer.class, action);
  }

  private static String unique(String prefixe) {
    return prefixe + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12)
        .toUpperCase();
  }
}
