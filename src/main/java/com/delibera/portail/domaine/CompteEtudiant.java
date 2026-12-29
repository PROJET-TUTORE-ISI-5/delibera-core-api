package com.delibera.portail.domaine;

import com.delibera.commun.entite.EntiteEcole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Accès d'un étudiant au portail (décision 0048). Le compte naît au premier code d'activation ;
 * l'étudiant choisit son mot de passe en employant le code. Un nouveau code remplace le
 * précédent et, une fois employé, le mot de passe : c'est aussi le « mot de passe oublié ».
 */
@Entity
@Table(name = "compte_etudiant")
public class CompteEtudiant extends EntiteEcole {

  @Column(name = "etudiant_id", nullable = false, updatable = false)
  private Long etudiantId;

  @Column(name = "mot_de_passe_hache", length = 100)
  private String motDePasseHache;

  @Column(name = "empreinte_code", length = 64)
  private String empreinteCode;

  @Column(name = "code_expire_le")
  private LocalDateTime codeExpireLe;

  @Column(name = "code_emis_le")
  private LocalDateTime codeEmisLe;

  @Column(name = "code_emis_par")
  private Long codeEmisPar;

  @Column(name = "nb_echecs", nullable = false)
  private int nbEchecs;

  @Column(name = "verrouille_jusqua")
  private LocalDateTime verrouilleJusqua;

  @Column(name = "derniere_connexion")
  private LocalDateTime derniereConnexion;

  protected CompteEtudiant() {}

  public CompteEtudiant(Long etudiantId) {
    this.etudiantId = Objects.requireNonNull(etudiantId, "etudiantId");
  }

  /** Nouveau code : remplace le précédent, et lève un verrouillage en cours. */
  public void emettreCode(String empreinte, LocalDateTime expireLe, Long emisPar,
      LocalDateTime maintenant) {
    this.empreinteCode = Objects.requireNonNull(empreinte, "empreinte");
    this.codeExpireLe = Objects.requireNonNull(expireLe, "expireLe");
    this.codeEmisLe = maintenant;
    this.codeEmisPar = emisPar;
    this.nbEchecs = 0;
    this.verrouilleJusqua = null;
  }

  /** Le code d'activation correspond et n'a pas expiré. */
  public boolean codeValable(String empreinte, LocalDateTime maintenant) {
    return empreinteCode != null && empreinteCode.equals(empreinte)
        && maintenant.isBefore(codeExpireLe);
  }

  /** Emploi du code : le mot de passe choisi remplace l'ancien, le code ne sert plus. */
  public void activer(String hache, LocalDateTime maintenant) {
    this.motDePasseHache = Objects.requireNonNull(hache, "hache");
    this.empreinteCode = null;
    this.codeExpireLe = null;
    reussir(maintenant);
  }

  public boolean estVerrouille(LocalDateTime maintenant) {
    return verrouilleJusqua != null && maintenant.isBefore(verrouilleJusqua);
  }

  /** Compte un échec ; au {@code max}-ième, verrouille le compte pendant {@code duree}. */
  public void echouer(int max, Duration duree, LocalDateTime maintenant) {
    nbEchecs++;
    if (nbEchecs >= max) {
      verrouilleJusqua = maintenant.plus(duree);
      nbEchecs = 0;
    }
  }

  public void reussir(LocalDateTime maintenant) {
    this.nbEchecs = 0;
    this.verrouilleJusqua = null;
    this.derniereConnexion = maintenant;
  }

  /** Code en attente d'emploi, encore valable. */
  public boolean aCodeEnAttente(LocalDateTime maintenant) {
    return codeExpireLe != null && maintenant.isBefore(codeExpireLe);
  }

  public boolean estActive() {
    return motDePasseHache != null;
  }

  public Long getEtudiantId() {
    return etudiantId;
  }

  public String getMotDePasseHache() {
    return motDePasseHache;
  }

  public LocalDateTime getCodeExpireLe() {
    return codeExpireLe;
  }

  public LocalDateTime getCodeEmisLe() {
    return codeEmisLe;
  }

  public LocalDateTime getVerrouilleJusqua() {
    return verrouilleJusqua;
  }

  public LocalDateTime getDerniereConnexion() {
    return derniereConnexion;
  }
}
