package com.delibera.audit.repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Critères de recherche dans le journal (CU11). Un critère nul est ignoré, sauf l'école.
 *
 * @param ecoleId école des entrées ; {@code null} : seulement les entrées sans école (plateforme)
 * @param depuis borne basse incluse, en UTC
 * @param avant borne haute exclue, en UTC
 * @param texte recherché dans l'objet et le motif, sans tenir compte de la casse ni des accents
 * @param actionsParmi codes d'action admis (filtre par catégorie) ; vide : aucune entrée
 * @param actionsHors codes d'action exclus (catégorie AUTRE)
 */
public record CriteresJournal(Long ecoleId, LocalDateTime depuis, LocalDateTime avant,
    Long utilisateurId, String action, String entite, Long entiteId, Long deliberationId,
    String texte, List<String> actionsParmi, List<String> actionsHors) {

  /** Toutes les entrées d'un objet, dans le périmètre de l'école. */
  public static CriteresJournal objet(Long ecoleId, String entite, Long entiteId) {
    return new CriteresJournal(ecoleId, null, null, null, null, entite, entiteId, null, null,
        null, null);
  }
}
