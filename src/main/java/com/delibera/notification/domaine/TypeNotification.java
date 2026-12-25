package com.delibera.notification.domaine;

/** Événement à l'origine d'une notification de la cloche (décision 0039). */
public enum TypeNotification {
  /** Désignation dans un jury : la personne désignée. */
  JURY_DESIGNATION,
  /** Séance ouverte : les membres du jury. */
  SEANCE_OUVERTE,
  /** PV définitif généré : le président du jury, seul à le signer. */
  PV_A_SIGNER,
  /** Résultats publiés : les membres du jury. */
  RESULTATS_PUBLIES,
  /** Réclamation enregistrée : le président du jury. */
  RECLAMATION_ENREGISTREE,
  /** Réouverture demandée sur une réclamation : le président du jury. */
  REOUVERTURE_DEMANDEE,
  /** Réouverture autorisée : la personne qui l'a demandée. */
  REOUVERTURE_AUTORISEE,
  /** Réclamation close : la personne qui l'a enregistrée. */
  RECLAMATION_CLOTUREE
}
