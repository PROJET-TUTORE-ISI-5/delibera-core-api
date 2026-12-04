package com.delibera.audit.service;

/**
 * Écriture du journal d'audit (interface {@code IJournal}, cahier de conception §6.1.8).
 *
 * <p>Les modules l'appellent depuis leurs services. L'auteur, l'école et l'adresse IP sont pris
 * dans le contexte de la requête (Spring Security, {@code ContexteEcole}), jamais passés par
 * l'appelant. {@code avant} et {@code apres} sont enregistrés en JSON : ils ne doivent contenir
 * ni mot de passe, ni jeton, ni secret TOTP, ni empreinte de mot de passe.
 *
 * <p>Appel interne seulement : aucune route ne l'expose, d'où l'absence de {@code @PreAuthorize}.
 */
public interface AuditService {

  /**
   * Journalise une modification dans la transaction de l'appelant : si elle est annulée, l'entrée
   * l'est aussi. Une transaction doit être en cours.
   */
  void journaliser(String action, String entite, Long entiteId, Object avant, Object apres);

  /**
   * Comme {@link #journaliser(String, String, Long, Object, Object)}, pour une action qui porte sur
   * une délibération ou qui a un motif.
   *
   * @param deliberationId délibération concernée, ou {@code null}
   * @param resume objet lisible (255 caractères au plus, tronqué sinon), ou {@code null}
   * @param motif motif saisi par l'auteur, ou {@code null}
   */
  void journaliser(String action, String entite, Long entiteId, Long deliberationId,
      String resume, String motif, Object avant, Object apres);

  /**
   * Journalise dans une transaction séparée : l'entrée reste même si la transaction de l'appelant
   * est annulée. Pour les refus d'accès (A8), les connexions et l'amorçage.
   */
  void journaliserHorsTransaction(String action, String entite, Long entiteId,
      Long deliberationId, String resume, String motif, Object avant, Object apres);
}
