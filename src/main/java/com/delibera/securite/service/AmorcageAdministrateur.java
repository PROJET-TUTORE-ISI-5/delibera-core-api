package com.delibera.securite.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.erreur.RegleMetierException;
import com.delibera.securite.config.AmorcageProprietes;
import com.delibera.securite.domaine.Role;
import com.delibera.securite.domaine.TypePerimetre;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.RoleRepository;
import com.delibera.securite.repository.UtilisateurRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Amorçage du premier administrateur de la plateforme (décision 0003), au démarrage, après les
 * migrations Flyway.
 *
 * <ul>
 *   <li>Un administrateur de la plateforme existe : les variables sont ignorées. S'il n'est pas
 *       encore activé et n'a plus de lien valable, un nouveau lien part.</li>
 *   <li>Sinon, avec {@code DELIBERA_ADMIN_EMAIL} : compte sans école, en attente d'activation,
 *       rôle {@code ADMIN_PLATEFORME} sur toute la plateforme, lien de 72 h, {@code COMPTE_CREE}
 *       journalisé avec le système pour auteur.</li>
 *   <li>Le démarrage n'est jamais bloqué, et les journaux ne contiennent jamais l'adresse.</li>
 * </ul>
 */
@Component
class AmorcageAdministrateur implements ApplicationRunner {

  static final String ROLE_PLATEFORME = "ADMIN_PLATEFORME";
  private static final Logger LOG = LoggerFactory.getLogger(AmorcageAdministrateur.class);

  private final AmorcageProprietes proprietes;
  private final UtilisateurRepository utilisateurs;
  private final RoleRepository roles;
  private final EmissionLienActivation liens;
  private final AuditService audit;
  private final TransactionTemplate transactions;
  private final Clock horloge;

  @Autowired
  AmorcageAdministrateur(AmorcageProprietes proprietes, UtilisateurRepository utilisateurs,
      RoleRepository roles, EmissionLienActivation liens, AuditService audit,
      PlatformTransactionManager gestionnaireTransactions) {
    this(proprietes, utilisateurs, roles, liens, audit,
        new TransactionTemplate(gestionnaireTransactions), Clock.systemUTC());
  }

  AmorcageAdministrateur(AmorcageProprietes proprietes, UtilisateurRepository utilisateurs,
      RoleRepository roles, EmissionLienActivation liens, AuditService audit,
      TransactionTemplate transactions, Clock horloge) {
    this.proprietes = proprietes;
    this.utilisateurs = utilisateurs;
    this.roles = roles;
    this.liens = liens;
    this.audit = audit;
    this.transactions = transactions;
    this.horloge = horloge;
  }

  @Override
  public void run(ApplicationArguments arguments) {
    try {
      transactions.executeWithoutResult(statut -> amorcer());
    } catch (RuntimeException erreur) {
      // Seule la classe de l'erreur : son message pourrait contenir l'adresse.
      LOG.error("Amorçage de l'administrateur de la plateforme impossible ({}). "
          + "Il sera retenté au prochain démarrage.", erreur.getClass().getName());
    }
  }

  void amorcer() {
    List<Utilisateur> administrateurs = utilisateurs.administrateursPlateforme();
    if (!administrateurs.isEmpty()) {
      administrateurs.stream()
          .filter(Utilisateur::estEnAttenteActivation)
          .filter(admin -> !liens.aUnLienValide(admin))
          .forEach(admin -> {
            liens.emettre(admin);
            LOG.info("Administrateur de la plateforme non activé (compte {}) : "
                + "nouveau lien d'activation envoyé.", admin.getId());
          });
      return;
    }
    if (vide(proprietes.email())) {
      LOG.warn("Aucun administrateur de la plateforme. Définissez DELIBERA_ADMIN_EMAIL, "
          + "DELIBERA_ADMIN_PRENOM et DELIBERA_ADMIN_NOM pour le créer au prochain démarrage.");
      return;
    }
    Utilisateur admin;
    try {
      admin = new Utilisateur(proprietes.email(), proprietes.prenom(), proprietes.nom(), null);
    } catch (RegleMetierException invalide) {
      LOG.error("Amorçage refusé ({}) : DELIBERA_ADMIN_EMAIL doit être une adresse valide, "
          + "DELIBERA_ADMIN_PRENOM et DELIBERA_ADMIN_NOM sont obligatoires. Aucun compte créé.",
          invalide.getCode());
      return;
    }
    if (utilisateurs.existsByEmail(admin.getEmail())) {
      LOG.error("Amorçage refusé : DELIBERA_ADMIN_EMAIL est déjà l'adresse d'un compte d'école. "
          + "Aucun compte créé.");
      return;
    }
    Role role = roles.findByCodeAndEcoleIdIsNull(ROLE_PLATEFORME)
        .orElseThrow(() -> new IllegalStateException("Rôle prédéfini " + ROLE_PLATEFORME
            + " absent : migration V5 non appliquée ?"));
    admin.affecter(role, TypePerimetre.ECOLE, null, LocalDate.now(horloge), null);
    utilisateurs.save(admin);
    audit.journaliser("COMPTE_CREE", "Utilisateur", admin.getId(), null,
        "Administrateur de la plateforme créé par l'amorçage", null, null, null);
    liens.emettre(admin);
    LOG.info("Administrateur de la plateforme créé (compte {}) : lien d'activation envoyé.",
        admin.getId());
  }

  private static boolean vide(String valeur) {
    return valeur == null || valeur.isBlank();
  }
}
