package com.delibera.securite.service;

import com.delibera.securite.service.EmetteurJetonAcces.JetonAcces;

/** Changement de l'école où travaille la session (décision 0044). */
public interface ChangementEcoleService {

  /**
   * Fait travailler la session dans une autre école du compte et émet un jeton d'accès pour
   * elle, sans nouvelle double authentification. L'école devient celle de la prochaine
   * connexion. Le changement est journalisé dans les deux écoles.
   *
   * @throws com.delibera.commun.erreur.RegleMetierException {@code ECOLE_INACCESSIBLE} si le
   *     compte n'a pas accès à l'école (rattachement absent, en attente, désactivé, ou école
   *     suspendue)
   * @throws EchecAuthentificationException {@code SESSION_REVOQUEE} si la session n'est pas celle
   *     du compte ou n'est plus ouverte
   */
  JetonAcces changer(Long utilisateurId, Long sessionId, Long ecoleId);
}
