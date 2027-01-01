package com.delibera.notification.service;

import com.delibera.audit.service.AuditService;
import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.Logo;
import com.delibera.ecole.service.TailleLogo;
import com.delibera.notification.config.NotificationProprietes;
import com.delibera.notification.domaine.Courriel;
import com.delibera.notification.repository.CourrielRepository;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tâche planifiée qui envoie les courriels dus de la file (décision 0005).
 *
 * <p>Chaque passage réserve un lot avec {@code FOR UPDATE SKIP LOCKED}, envoie chaque courriel,
 * puis enregistre le succès ou l'échec dans la même transaction. Les journaux applicatifs ne
 * contiennent ni l'adresse, ni le lien, ni le jeton : seulement le type et l'identifiant.
 */
@Component
class EnvoiCourriels {

  private static final Logger LOG = LoggerFactory.getLogger(EnvoiCourriels.class);
  /** 36 px affichés, rendus en double densité. */
  /**
   * Logo de l'en-tête : 36 px de haut, 108 px de large au plus, proportions gardées
   * (décision 0052) ; le PNG joint est au double, pour les écrans haute densité.
   */
  private static final int LOGO_HAUTEUR = 36;
  private static final int LOGO_LARGEUR_MAX = 108;

  private final CourrielRepository courriels;
  private final ChiffrementAes chiffrement;
  private final JsonMapper json;
  private final RenduCourriel rendu;
  private final JavaMailSender serveurSmtp;
  private final AuditService audit;
  private final EcoleService ecoles;
  private final NotificationProprietes proprietes;
  private final TransactionTemplate transactions;
  private final Clock horloge;

  @Autowired
  EnvoiCourriels(CourrielRepository courriels, ChiffrementAes chiffrement, JsonMapper json,
      RenduCourriel rendu, JavaMailSender serveurSmtp, AuditService audit, EcoleService ecoles,
      NotificationProprietes proprietes, PlatformTransactionManager gestionnaireTransactions) {
    this(courriels, chiffrement, json, rendu, serveurSmtp, audit, ecoles, proprietes,
        new TransactionTemplate(gestionnaireTransactions), Clock.systemUTC());
  }

  EnvoiCourriels(CourrielRepository courriels, ChiffrementAes chiffrement, JsonMapper json,
      RenduCourriel rendu, JavaMailSender serveurSmtp, AuditService audit, EcoleService ecoles,
      NotificationProprietes proprietes, TransactionTemplate transactions, Clock horloge) {
    this.courriels = courriels;
    this.chiffrement = chiffrement;
    this.json = json;
    this.rendu = rendu;
    this.serveurSmtp = serveurSmtp;
    this.audit = audit;
    this.ecoles = ecoles;
    this.proprietes = proprietes;
    this.transactions = transactions;
    this.horloge = horloge;
  }

  @Scheduled(fixedDelayString = "${delibera.notification.intervalle:10s}",
      initialDelayString = "${delibera.notification.intervalle:10s}")
  void passagePlanifie() {
    if (proprietes.envoiActif()) {
      envoyerDus();
    }
  }

  /** Envoie un lot de courriels dus ; renvoie le nombre de courriels traités. */
  int envoyerDus() {
    Integer traites = transactions.execute(statut -> {
      List<Courriel> lot = courriels.reserverAEnvoyer(LocalDateTime.now(horloge),
          proprietes.tailleLot());
      lot.forEach(this::traiter);
      return lot.size();
    });
    return traites == null ? 0 : traites;
  }

  /** Envoie un courriel réservé et enregistre le résultat. Appelé dans une transaction. */
  void traiter(Courriel courriel) {
    try {
      @SuppressWarnings("unchecked")
      Map<String, Object> variables = json.readValue(
          chiffrement.dechiffrer(courriel.getVariablesChiffrees()), Map.class);
      Optional<LogoJoint> logo = logo(courriel.getEcoleId());
      if (logo.isPresent()) {
        variables.put("logoEcole", true);
        variables.put("logoLargeur", logo.get().largeur());
        variables.put("logoHauteur", logo.get().hauteur());
      }
      RenduCourriel.Corps corps = rendu.rendre(courriel.getType(), variables);
      MimeMessage message = serveurSmtp.createMimeMessage();
      MimeMessageHelper aide = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
      aide.setFrom(proprietes.expediteur(), RenduCourriel.nomExpediteur(variables));
      aide.setTo(courriel.getDestinataire());
      aide.setSubject(corps.objet());
      aide.setText(corps.texte(), corps.html());
      if (logo.isPresent()) {
        aide.addInline("logo-ecole", new ByteArrayResource(logo.get().png()), "image/png");
      }
      serveurSmtp.send(message);
      courriel.marquerEnvoye(LocalDateTime.now(horloge));
      LOG.info("Courriel {} n° {} envoyé", courriel.getType(), courriel.getId());
    } catch (Exception e) {
      enregistrerEchec(courriel, e);
    }
  }

  /**
   * Logo de l'école en PNG, joint au message (décision 0034) ; sans logo ou s'il ne se lit pas,
   * l'en-tête garde le sigle : le courriel part quand même.
   */
  private Optional<LogoJoint> logo(Long ecoleId) {
    if (ecoleId == null) {
      return Optional.empty();
    }
    try {
      return ecoles.logoPng(ecoleId, 2 * LOGO_LARGEUR_MAX, 2 * LOGO_HAUTEUR).map(png -> {
        TailleLogo taille = new Logo(png, Logo.PNG).taille()
            .dans(LOGO_LARGEUR_MAX, LOGO_HAUTEUR);
        return new LogoJoint(png, Math.max(1, Math.round(taille.largeur())),
            Math.max(1, Math.round(taille.hauteur())));
      });
    } catch (RuntimeException e) {
      LOG.warn("Logo de l'école {} illisible ({}) : courriel sans logo", ecoleId,
          e.getClass().getSimpleName());
      return Optional.empty();
    }
  }

  private void enregistrerEchec(Courriel courriel, Exception erreur) {
    String typeErreur = erreur.getClass().getSimpleName();
    boolean abandonne = courriel.enregistrerEchec(LocalDateTime.now(horloge), typeErreur,
        proprietes.delaisNouvelleTentative());
    if (!abandonne) {
      LOG.warn("Courriel {} n° {} : échec de la tentative {} ({}), nouvelle tentative à {}",
          courriel.getType(), courriel.getId(), courriel.getNbTentatives(), typeErreur,
          courriel.getProchaineTentative());
      return;
    }
    LOG.error("Courriel {} n° {} abandonné après {} tentatives ({})", courriel.getType(),
        courriel.getId(), courriel.getNbTentatives(), typeErreur);
    ContexteEcole.executerPour(courriel.getEcoleId(), () -> {
      audit.journaliser("COURRIEL_ECHEC", "Courriel", courriel.getId(), null,
          Map.of("type", courriel.getType().name(),
              "tentatives", courriel.getNbTentatives(),
              "erreur", typeErreur));
      return null;
    });
  }

  /** Logo joint au courriel, et sa taille d'affichage en pixels (décision 0052). */
  private record LogoJoint(byte[] png, long largeur, long hauteur) {}
}
