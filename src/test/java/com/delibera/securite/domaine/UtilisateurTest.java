package com.delibera.securite.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class UtilisateurTest {

  private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 5, 10, 0);
  private static final Duration QUINZE_MIN = Duration.ofMinutes(15);

  private static Utilisateur paul() {
    return new Utilisateur("  Paul.Mbida@SJI.cm ", "Paul", "Mbida", 7L);
  }

  @Test
  void unNouveauCompteEstActifEtEnAttenteDActivation() {
    Utilisateur paul = paul();

    assertThat(paul.getEmail()).isEqualTo("paul.mbida@sji.cm");
    assertThat(paul.isActif()).isTrue();
    assertThat(paul.estEnAttenteActivation()).isTrue();
    assertThat(paul.estAdministrateurPlateforme()).isFalse();
    assertThat(paul.aSecretTotp()).isFalse();
  }

  @Test
  void unEmailMalFormeOuDesNomsVidesSontRefuses() {
    assertThatThrownBy(() -> new Utilisateur("paul.sji.cm", "Paul", "Mbida", 7L))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> new Utilisateur("paul@sji.cm", " ", "Mbida", 7L))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> new Utilisateur("paul@sji.cm", "Paul", null, 7L))
        .isInstanceOf(RegleMetierException.class);
  }

  @Test
  void leCinquiemeEchecVerrouilleQuinzeMinutes() {
    Utilisateur paul = paul();

    for (int i = 0; i < 4; i++) {
      assertThat(paul.enregistrerEchec(5, QUINZE_MIN, T0)).isFalse();
    }
    assertThat(paul.tentativesRestantes(5)).isEqualTo(1);
    assertThat(paul.enregistrerEchec(5, QUINZE_MIN, T0)).isTrue();

    assertThat(paul.estVerrouille(T0.plusMinutes(14))).isTrue();
    assertThat(paul.estVerrouille(T0.plusMinutes(15))).isFalse();
    assertThat(paul.getVerrouilleJusqua()).isEqualTo(T0.plusMinutes(15));
  }

  @Test
  void apresLeVerrouillageLeCompteurRepartDeZero() {
    Utilisateur paul = paul();
    for (int i = 0; i < 5; i++) {
      paul.enregistrerEchec(5, QUINZE_MIN, T0);
    }

    assertThat(paul.enregistrerEchec(5, QUINZE_MIN, T0.plusMinutes(20))).isFalse();

    assertThat(paul.getNbEchecs()).isEqualTo(1);
    assertThat(paul.estVerrouille(T0.plusMinutes(20))).isFalse();
  }

  @Test
  void deverrouillerEffaceLeVerrouillageEtLeCompteur() {
    Utilisateur paul = paul();
    for (int i = 0; i < 5; i++) {
      paul.enregistrerEchec(5, QUINZE_MIN, T0);
    }

    paul.deverrouiller();

    assertThat(paul.estVerrouille(T0)).isFalse();
    assertThat(paul.getNbEchecs()).isZero();
  }

  @Test
  void changerLeMotDePasseActiveLeCompteEtLeveLObligation() {
    Utilisateur paul = paul();
    paul.imposerChangementMotDePasse();

    paul.changerMotDePasse("$2a$10$empreinte", T0);

    assertThat(paul.estEnAttenteActivation()).isFalse();
    assertThat(paul.isDoitChangerMotDePasse()).isFalse();
    assertThat(paul.getMotDePasseModifieLe()).isEqualTo(T0);
  }

  @Test
  void leSecretEnAttenteNeRemplaceLAncienQuApresConfirmation() {
    Utilisateur paul = paul();
    paul.preparerSecretTotp("ancien");
    paul.confirmerSecretTotp(T0);

    paul.preparerSecretTotp("nouveau");
    assertThat(paul.getSecretTotpChiffre()).isEqualTo("ancien");

    paul.confirmerSecretTotp(T0.plusDays(1));
    assertThat(paul.getSecretTotpChiffre()).isEqualTo("nouveau");
    assertThat(paul.getSecretTotpEnAttenteChiffre()).isNull();
    assertThat(paul.getTotpEnregistreLe()).isEqualTo(T0.plusDays(1));
  }

  @Test
  void reinitialiserLaDoubleAuthentificationEffaceLesSecrets() {
    Utilisateur paul = paul();
    paul.preparerSecretTotp("secret");
    paul.confirmerSecretTotp(T0);
    paul.preparerSecretTotp("en-attente");

    paul.reinitialiserDoubleAuthentification();

    assertThat(paul.aSecretTotp()).isFalse();
    assertThat(paul.getSecretTotpEnAttenteChiffre()).isNull();
    assertThat(paul.getTotpEnregistreLe()).isNull();
    assertThatThrownBy(() -> paul.confirmerSecretTotp(T0))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void unRoleDUneAutreEcoleOuDeLaPlateformeNeSAffectePas() {
    Utilisateur paul = paul();
    Role autreEcole = new Role("LECTEUR", "Lecteur", 8L);
    Role plateforme = Role.predefini("ADMIN_PLATEFORME", "Plateforme", RoleTest.ECOLE_GERER);
    LocalDate jour = LocalDate.of(2026, 12, 5);

    assertThatThrownBy(() -> paul.affecter(autreEcole, TypePerimetre.ECOLE, null, jour, null))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> paul.affecter(plateforme, TypePerimetre.ECOLE, null, jour, null))
        .isInstanceOf(RegleMetierException.class);
  }

  @Test
  void lAdministrateurDeLaPlateformeNeRecoitQueLeRoleDeLaPlateforme() {
    Utilisateur admin = new Utilisateur("admin@delibera.cm", "Ada", "Admin", null);
    Role plateforme = Role.predefini("ADMIN_PLATEFORME", "Plateforme", RoleTest.ECOLE_GERER);
    Role auditeur = Role.predefini("AUDITEUR", "Auditeur", RoleTest.DOSSIER_CONSULTER);
    LocalDate jour = LocalDate.of(2026, 12, 5);

    admin.affecter(plateforme, TypePerimetre.ECOLE, null, jour, null);

    assertThat(admin.affectationsValides(jour)).hasSize(1);
    assertThatThrownBy(() -> admin.affecter(auditeur, TypePerimetre.ECOLE, null, jour, null))
        .isInstanceOf(RegleMetierException.class);
  }

  @Test
  void unCompteDEcoleEstRattacheASonEcoleQuiDevientSaDerniereEcole() {
    Utilisateur paul = paul();

    assertThat(paul.peutTravaillerDans(7L)).isTrue();
    assertThat(paul.peutTravaillerDans(8L)).isFalse();
    assertThat(paul.getDerniereEcoleId()).isEqualTo(7L);
    assertThat(new Utilisateur("admin@delibera.cm", "A", "B", null).getRattachements()).isEmpty();
  }

  @Test
  void uneInvitationNOuvreLEcoleQuApresAcceptation() {
    Utilisateur paul = paul();
    paul.inviter(8L, T0);

    assertThat(paul.peutTravaillerDans(8L)).isFalse();
    paul.accepterInvitation(8L, T0.plusDays(1));
    assertThat(paul.peutTravaillerDans(8L)).isTrue();
    assertThat(paul.rattachement(8L).orElseThrow().getAccepteLe()).isEqualTo(T0.plusDays(1));
    assertThatThrownBy(() -> paul.inviter(8L, T0)).isInstanceOf(RegleMetierException.class)
        .extracting("code").isEqualTo("DEJA_RATTACHE");
    assertThatThrownBy(() -> paul.accepterInvitation(9L, T0))
        .extracting("code").isEqualTo("INVITATION_INTROUVABLE");
  }

  @Test
  void chaqueAffectationNeVautQueDansSonEcole() {
    Utilisateur paul = paul();
    paul.inviter(8L, T0);
    Role auditeur = Role.predefini("AUDITEUR", "Auditeur", RoleTest.DOSSIER_CONSULTER);
    Role president = Role.predefini("PRESIDENT", "Président", RoleTest.DOSSIER_CONSULTER);
    LocalDate jour = LocalDate.of(2026, 12, 5);
    paul.affecter(auditeur, TypePerimetre.ECOLE, null, jour, null);
    // Préparée pendant l'invitation (décision 0044)
    paul.affecterDans(8L, president, TypePerimetre.ECOLE, null, jour, null);

    assertThat(paul.affectationsValides(jour, 7L)).extracting(a -> a.getRole().getCode())
        .containsExactly("AUDITEUR");
    assertThat(paul.affectationsValides(jour, 8L)).extracting(a -> a.getRole().getCode())
        .containsExactly("PRESIDENT");
    assertThatThrownBy(() -> paul.affecterDans(9L, auditeur, TypePerimetre.ECOLE, null, jour,
        null)).extracting("code").isEqualTo("ROLE_HORS_ECOLE");
  }

  @Test
  void seulesLesAffectationsDuJourSontValides() {
    Utilisateur paul = paul();
    Role auditeur = Role.predefini("AUDITEUR", "Auditeur", RoleTest.DOSSIER_CONSULTER);
    LocalDate debut = LocalDate.of(2026, 9, 1);
    AffectationRole affectation =
        paul.affecter(auditeur, TypePerimetre.CYCLE, 3L, debut, LocalDate.of(2027, 8, 31));

    assertThat(paul.affectationsValides(LocalDate.of(2026, 12, 5))).containsExactly(affectation);
    assertThat(paul.affectationsValides(LocalDate.of(2027, 9, 1))).isEmpty();

    paul.retirerAffectation(affectation);
    assertThat(paul.getAffectations()).isEmpty();
  }
}
