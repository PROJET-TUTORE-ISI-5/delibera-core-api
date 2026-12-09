package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;

/**
 * Chaque méthode d'{@link AuthService} s'exécute dans une transaction : le journal d'audit l'exige
 * (Propagation.MANDATORY). Une méthode par défaut de l'interface échapperait au
 * {@code @Transactional} posé sur {@link AuthServiceImpl} (régression du 09/12/2026 : connexion
 * web en erreur 500 après l'ajout du canal de session).
 */
class AuthServiceTransactionsTest {

  @Test
  void toutesLesMethodesDuServiceSontTransactionnelles() {
    AnnotationTransactionAttributeSource source = new AnnotationTransactionAttributeSource();

    for (Method methode : AuthService.class.getMethods()) {
      assertThat(source.getTransactionAttribute(methode, AuthServiceImpl.class))
          .as("transaction de %s", methode)
          .isNotNull();
    }
  }
}
