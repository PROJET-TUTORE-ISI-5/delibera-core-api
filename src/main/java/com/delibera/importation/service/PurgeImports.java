package com.delibera.importation.service;

import com.delibera.importation.domaine.ImportFichier;
import com.delibera.importation.repository.ImportFichierRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Supprime les aperçus non validés au bout de 24 heures (décision 0009), avec le contenu de leur
 * fichier. Toutes les écoles sont traitées : la requête est native, hors filtre d'isolation.
 */
@Component
class PurgeImports {

  private static final Logger LOG = LoggerFactory.getLogger(PurgeImports.class);

  private final ImportFichierRepository imports;
  private final TransactionTemplate transactions;
  private final Clock horloge;

  @Autowired
  PurgeImports(ImportFichierRepository imports, PlatformTransactionManager transactions) {
    this(imports, new TransactionTemplate(transactions), Clock.systemUTC());
  }

  PurgeImports(ImportFichierRepository imports, TransactionTemplate transactions, Clock horloge) {
    this.imports = imports;
    this.transactions = transactions;
    this.horloge = horloge;
  }

  @Scheduled(cron = "${delibera.importation.purge:0 7 * * * *}")
  void passagePlanifie() {
    purger();
  }

  /** Supprime les imports expirés ; renvoie leur nombre. */
  int purger() {
    LocalDateTime limite = LocalDateTime.now(horloge).minus(ImportFichier.DUREE_ATTENTE);
    Integer supprimes = transactions.execute(statut -> imports.purgerEnAttente(limite));
    int nombre = supprimes == null ? 0 : supprimes;
    if (nombre > 0) {
      LOG.info("{} import(s) en attente supprimé(s) après expiration", nombre);
    }
    return nombre;
  }
}
