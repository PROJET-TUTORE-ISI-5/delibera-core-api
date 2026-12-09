package com.delibera.securite.domaine;

/**
 * Client qui a ouvert une session (décision 0008) : le site web, avec le jeton de renouvellement
 * dans un cookie, ou l'application mobile, avec le jeton dans le corps des réponses.
 */
public enum CanalSession {
  WEB,
  MOBILE
}
