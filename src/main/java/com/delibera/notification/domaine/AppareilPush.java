package com.delibera.notification.domaine;

import com.delibera.commun.entite.EntiteBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * Appareil d'un compte inscrit aux notifications push (décision 0051). Un jeton appartient à un
 * seul compte : un autre compte qui l'inscrit sur le même appareil le reprend. L'appareil n'est
 * pas rattaché à une école : il reçoit les notifications de toutes les écoles du compte.
 */
@Entity
@Table(name = "appareil_push")
public class AppareilPush extends EntiteBase {

  /** Longueur maximale d'un jeton ou d'une adresse d'abonnement. */
  public static final int JETON_MAX = 1000;
  /** Longueur maximale du libellé de l'appareil. */
  public static final int LIBELLE_MAX = 100;

  @Column(name = "utilisateur_id", nullable = false)
  private Long utilisateurId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private CanalPush canal;

  @Column(nullable = false, length = JETON_MAX, updatable = false)
  private String jeton;

  @Column(name = "cle_p256dh", length = 200)
  private String cleP256dh;

  @Column(name = "cle_auth", length = 100)
  private String cleAuth;

  @Column(length = LIBELLE_MAX)
  private String libelle;

  protected AppareilPush() {
    // JPA
  }

  public AppareilPush(Long utilisateurId, CanalPush canal, String jeton, String cleP256dh,
      String cleAuth, String libelle) {
    this.jeton = jeton;
    inscrire(utilisateurId, canal, cleP256dh, cleAuth, libelle);
  }

  /** (Ré)inscrit l'appareil pour ce compte, avec ses clés et son libellé du moment. */
  public final void inscrire(Long utilisateur, CanalPush canalPush, String p256dh, String auth,
      String libelleAppareil) {
    this.utilisateurId = utilisateur;
    this.canal = canalPush;
    this.cleP256dh = p256dh;
    this.cleAuth = auth;
    this.libelle = libelleAppareil;
  }

  public Long getUtilisateurId() {
    return utilisateurId;
  }

  public CanalPush getCanal() {
    return canal;
  }

  public String getJeton() {
    return jeton;
  }

  public String getCleP256dh() {
    return cleP256dh;
  }

  public String getCleAuth() {
    return cleAuth;
  }

  public String getLibelle() {
    return libelle;
  }
}
