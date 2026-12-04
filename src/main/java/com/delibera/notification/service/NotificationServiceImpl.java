package com.delibera.notification.service;

import com.delibera.commun.chiffrement.ChiffrementAes;
import com.delibera.commun.isolation.ContexteEcole;
import com.delibera.notification.domaine.Courriel;
import com.delibera.notification.repository.CourrielRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** Implémentation de {@link NotificationService} : ajout à la file d'envoi. */
@Service
class NotificationServiceImpl implements NotificationService {

  private final CourrielRepository courriels;
  private final ChiffrementAes chiffrement;
  private final JsonMapper json;
  private final Clock horloge;

  @Autowired
  NotificationServiceImpl(CourrielRepository courriels, ChiffrementAes chiffrement,
      JsonMapper json) {
    this(courriels, chiffrement, json, Clock.systemUTC());
  }

  NotificationServiceImpl(CourrielRepository courriels, ChiffrementAes chiffrement,
      JsonMapper json, Clock horloge) {
    this.courriels = courriels;
    this.chiffrement = chiffrement;
    this.json = json;
    this.horloge = horloge;
  }

  @Override
  @Transactional
  public void envoyer(DemandeCourriel demande) {
    String variables = chiffrement.chiffrer(json.writeValueAsString(demande.variables()));
    courriels.save(new Courriel(demande.type(), demande.destinataire(), variables,
        ContexteEcole.ecoleCourante().orElse(null), LocalDateTime.now(horloge)));
  }
}
