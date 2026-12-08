package com.delibera.audit.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Lectures agrégées du journal pour la console de la plateforme (CU15, M2) : nombres par école et
 * historique des actions sur une école. Jamais de contenu académique (BNF13). La consultation
 * détaillée du journal (CU11) viendra à l'itération 4.
 */
public interface StatistiquesAudit {

  /**
   * Connexions réussies ({@code CONNEXION_REUSSIE}) par école et par mois (UTC), depuis l'instant
   * donné. Une école ou un mois sans connexion est absent.
   *
   * @param depuis instant UTC de début, inclus
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  Map<Long, Map<YearMonth, Long>> connexionsParEcoleEtMois(LocalDateTime depuis);

  /** Connexions réussies des utilisateurs d'une école depuis l'instant UTC donné. */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  long connexions(Long ecoleId, LocalDateTime depuis);

  /**
   * Actions dont le code commence par le préfixe, sur une entité donnée, de la plus récente à la
   * plus ancienne. Par exemple {@code ("Ecole", 3, "ECOLE_")}.
   */
  @PreAuthorize("hasAuthority('ECOLE_GERER')")
  List<EntreeHistorique> historique(String entite, Long entiteId, String prefixeAction);

  /**
   * Entrée de l'historique d'une entité. Sans les valeurs avant et après, qui peuvent contenir
   * des données de l'école.
   *
   * @param auteurId compte auteur ; nul pour le système
   */
  record EntreeHistorique(String action, Instant date, Long auteurId, String resume,
      String motif) {}
}
