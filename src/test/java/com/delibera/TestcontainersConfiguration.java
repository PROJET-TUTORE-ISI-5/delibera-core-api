package com.delibera;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base PostgreSQL 16 jetable pour les tests d'intégration (Docker requis).
 *
 * <p>Le conteneur est réutilisable d'un lancement à l'autre si le poste l'autorise
 * ({@code testcontainers.reuse.enable=true} dans {@code ~/.testcontainers.properties}) : environ
 * 50 s de gagnées par lancement. Sans ce réglage, et en CI, un conteneur neuf est créé à chaque
 * fois.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

  @Bean
  @ServiceConnection
  PostgreSQLContainer postgres() {
    return new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"))
        .withReuse(true);
  }
}
