package com.delibera.audit.repository;

import com.delibera.audit.domaine.JournalAudit;
import org.springframework.data.repository.Repository;

/**
 * Écriture du journal d'audit. Volontairement limité à l'ajout : aucune méthode de modification
 * ni de suppression (BNF03). Les lectures de CU11 viendront avec l'itération 4.
 */
public interface JournalAuditRepository extends Repository<JournalAudit, Long> {

  JournalAudit save(JournalAudit entree);
}
