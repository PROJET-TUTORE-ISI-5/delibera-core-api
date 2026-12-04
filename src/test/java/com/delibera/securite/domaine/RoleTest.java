package com.delibera.securite.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.delibera.commun.erreur.RegleMetierException;
import org.junit.jupiter.api.Test;

class RoleTest {

  static final Permission ECOLE_GERER = new Permission("ECOLE_GERER", "Gérer les écoles", "M2");
  static final Permission DOSSIER_CONSULTER =
      new Permission("DOSSIER_CONSULTER", "Consulter les dossiers", "M7");
  static final Permission STATS_CONSULTER =
      new Permission("STATS_CONSULTER", "Consulter les statistiques", "M8");

  @Test
  void unRolePersonnaliseAccordeEtRetireDesPermissions() {
    Role role = new Role("lecteur", "Lecteur", 7L);

    role.accorder(DOSSIER_CONSULTER);
    role.accorder(STATS_CONSULTER);
    role.retirer(STATS_CONSULTER);

    assertThat(role.getCode()).isEqualTo("LECTEUR");
    assertThat(role.isPredefini()).isFalse();
    assertThat(role.accorde("DOSSIER_CONSULTER")).isTrue();
    assertThat(role.accorde("STATS_CONSULTER")).isFalse();
  }

  @Test
  void ecoleGererNEstJamaisAccordeeAUneEcole() {
    Role role = new Role("ADMIN", "Admin", 7L);

    assertThatThrownBy(() -> role.accorder(ECOLE_GERER))
        .isInstanceOf(RegleMetierException.class)
        .hasMessageContaining("ECOLE_GERER");
  }

  @Test
  void unRolePredefiniEstEnLectureSeule() {
    Role auditeur = Role.predefini("AUDITEUR", "Auditeur", DOSSIER_CONSULTER);

    assertThatThrownBy(() -> auditeur.accorder(STATS_CONSULTER))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> auditeur.retirer(DOSSIER_CONSULTER))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> auditeur.renommer("Contrôleur"))
        .isInstanceOf(RegleMetierException.class);
  }

  @Test
  void dupliquerCreeUnRoleDEcoleAvecLesMemesPermissions() {
    Role auditeur = Role.predefini("AUDITEUR", "Auditeur", DOSSIER_CONSULTER, STATS_CONSULTER);

    Role copie = auditeur.dupliquer("AUDITEUR_CYCLE", "Auditeur de cycle", 7L);

    assertThat(copie.isPredefini()).isFalse();
    assertThat(copie.getEcoleId()).isEqualTo(7L);
    assertThat(copie.getPermissions()).containsExactlyInAnyOrder(DOSSIER_CONSULTER,
        STATS_CONSULTER);
    copie.retirer(STATS_CONSULTER);
    assertThat(auditeur.accorde("STATS_CONSULTER")).isTrue();
  }

  @Test
  void dupliquerLeRoleDeLaPlateformeNeRecopiePasEcoleGerer() {
    Role plateforme = Role.predefini("ADMIN_PLATEFORME", "Administrateur de la plateforme",
        ECOLE_GERER);

    assertThat(plateforme.dupliquer("COPIE", "Copie", 7L).getPermissions()).isEmpty();
  }

  @Test
  void codeEtLibelleSontObligatoires() {
    assertThatThrownBy(() -> new Role(" ", "Lecteur", 7L))
        .isInstanceOf(RegleMetierException.class);
    assertThatThrownBy(() -> new Role("LECTEUR", null, 7L))
        .isInstanceOf(RegleMetierException.class);
  }
}
