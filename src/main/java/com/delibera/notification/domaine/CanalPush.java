package com.delibera.notification.domaine;

/** Canal d'un appareil inscrit aux notifications push (décision 0051). */
public enum CanalPush {
  /** Application mobile, par le service push d'Expo. */
  EXPO,
  /** Navigateur, par Web Push (VAPID). */
  WEB
}
