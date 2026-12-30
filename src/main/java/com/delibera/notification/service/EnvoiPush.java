package com.delibera.notification.service;

import com.delibera.notification.config.PushProprietes;
import com.delibera.notification.domaine.AppareilPush;
import com.delibera.notification.domaine.CanalPush;
import com.delibera.notification.repository.AppareilPushRepository;
import com.delibera.notification.repository.NotificationRepository;
import com.delibera.notification.repository.NotificationRepository.APousser;
import com.delibera.notification.service.EnvoyeurPush.MessagePush;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tâche planifiée qui pousse les nouvelles notifications de la cloche vers les appareils inscrits
 * (décision 0051). Une seule tentative : la cloche reste la référence, le push n'est qu'un
 * signal. Les journaux applicatifs ne contiennent ni jeton ni texte de notification.
 */
@Component
class EnvoiPush {

  private static final Logger LOG = LoggerFactory.getLogger(EnvoiPush.class);

  private final NotificationRepository notifications;
  private final AppareilPushRepository appareils;
  private final List<EnvoyeurPush> envoyeurs;
  private final PushProprietes proprietes;
  private final TransactionTemplate transactions;
  private final Clock horloge;

  @Autowired
  EnvoiPush(NotificationRepository notifications, AppareilPushRepository appareils,
      List<EnvoyeurPush> envoyeurs, PushProprietes proprietes,
      PlatformTransactionManager gestionnaireTransactions) {
    this(notifications, appareils, envoyeurs, proprietes,
        new TransactionTemplate(gestionnaireTransactions), Clock.systemUTC());
  }

  EnvoiPush(NotificationRepository notifications, AppareilPushRepository appareils,
      List<EnvoyeurPush> envoyeurs, PushProprietes proprietes, TransactionTemplate transactions,
      Clock horloge) {
    this.notifications = notifications;
    this.appareils = appareils;
    this.envoyeurs = List.copyOf(envoyeurs);
    this.proprietes = proprietes;
    this.transactions = transactions;
    this.horloge = horloge;
  }

  @Scheduled(fixedDelayString = "${delibera.push.intervalle:10s}",
      initialDelayString = "${delibera.push.intervalle:10s}")
  void passagePlanifie() {
    if (proprietes.actif()) {
      pousserDues();
    }
  }

  /** Pousse un lot de notifications ; rend le nombre de notifications traitées. */
  int pousserDues() {
    Integer traitees = transactions.execute(statut -> {
      List<APousser> lot = notifications.reserverAPousser(proprietes.tailleLot());
      if (lot.isEmpty()) {
        return 0;
      }
      Map<Long, List<AppareilPush>> parCompte = appareils.findByUtilisateurIdIn(
              lot.stream().map(APousser::getDestinataireId).collect(Collectors.toSet()))
          .stream().collect(Collectors.groupingBy(AppareilPush::getUtilisateurId));
      Map<CanalPush, List<MessagePush>> parCanal = new EnumMap<>(CanalPush.class);
      for (APousser n : lot) {
        for (AppareilPush a : parCompte.getOrDefault(n.getDestinataireId(), List.of())) {
          parCanal.computeIfAbsent(a.getCanal(), c -> new ArrayList<>()).add(message(n, a));
        }
      }
      Set<String> refuses = new HashSet<>();
      parCanal.forEach((canal, messages) -> refuses.addAll(envoyer(canal, messages)));
      if (!refuses.isEmpty()) {
        appareils.retirerJetons(refuses);
      }
      notifications.marquerPoussees(lot.stream().map(APousser::getId).toList(),
          LocalDateTime.now(horloge));
      return lot.size();
    });
    return traitees == null ? 0 : traitees;
  }

  private Set<String> envoyer(CanalPush canal, List<MessagePush> messages) {
    EnvoyeurPush envoyeur = envoyeurs.stream().filter(e -> e.canal() == canal).findFirst()
        .orElse(null);
    if (envoyeur == null) {
      return Set.of();
    }
    try {
      return envoyeur.envoyer(messages);
    } catch (RuntimeException panne) {
      LOG.warn("Envoi push {} impossible pour {} message(s) : {}", canal, messages.size(),
          panne.getClass().getSimpleName());
      return Set.of();
    }
  }

  private static MessagePush message(APousser n, AppareilPush a) {
    Map<String, Object> donnees = new LinkedHashMap<>();
    donnees.put("notificationId", n.getId());
    donnees.put("type", n.getType());
    if (n.getDeliberationId() != null) {
      donnees.put("deliberationId", n.getDeliberationId());
    }
    return new MessagePush(a.getJeton(), a.getCleP256dh(), a.getCleAuth(), n.getTitre(),
        n.getMessage(), donnees);
  }
}
