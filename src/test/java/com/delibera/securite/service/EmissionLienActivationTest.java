package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.notification.domaine.TypeCourriel;
import com.delibera.notification.service.DemandeCourriel;
import com.delibera.notification.service.NotificationService;
import com.delibera.securite.domaine.JetonUtilisateur;
import com.delibera.securite.domaine.TypeJeton;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.JetonUtilisateurRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class EmissionLienActivationTest {

  private final AuthServiceImplTest.HorlogeReglable horloge =
      new AuthServiceImplTest.HorlogeReglable(Instant.parse("2026-12-05T09:14:00Z"));
  private final List<JetonUtilisateur> enBase = new ArrayList<>();
  private EcoleService ecoles;
  private NotificationService notifications;
  private EmissionLienActivation liens;

  @BeforeEach
  void preparer() {
    JetonUtilisateurRepository jetons = mock(JetonUtilisateurRepository.class);
    when(jetons.save(any())).thenAnswer(i -> {
      enBase.add(i.getArgument(0));
      return i.getArgument(0);
    });
    when(jetons.findByUtilisateurIdAndTypeAndUtiliseFalse(any(), any())).thenAnswer(i ->
        enBase.stream().filter(j -> !j.isUtilise()).toList());
    ecoles = mock(EcoleService.class);
    notifications = mock(NotificationService.class);
    liens = new EmissionLienActivation(jetons, ecoles, notifications, ProprietesDeTest.SECURITE,
        horloge);
  }

  private static Utilisateur compte(Long ecoleId) {
    Utilisateur utilisateur = new Utilisateur("paul@sji.cm", "Paul", "Mbida", ecoleId);
    ReflectionTestUtils.setField(utilisateur, "id", 1L);
    return utilisateur;
  }

  private DemandeCourriel courrielEnvoye() {
    ArgumentCaptor<DemandeCourriel> capture = ArgumentCaptor.forClass(DemandeCourriel.class);
    verify(notifications).envoyer(capture.capture());
    return capture.getValue();
  }

  @Test
  void leLienDureSoixanteDouzeHeuresEtNeContientQueLeJetonEnClair() {
    when(ecoles.infos(7L)).thenReturn(Optional.of(new InfosEcole(7L, "Saint Jean Ingénieur",
        "SJI", "Africa/Douala", true, true)));
    Utilisateur paul = compte(7L);

    liens.emettre(paul);

    JetonUtilisateur jeton = enBase.getFirst();
    assertThat(jeton.getType()).isEqualTo(TypeJeton.ACTIVATION);
    assertThat(jeton.getExpireLe()).isEqualTo(LocalDateTime.of(2026, 12, 8, 9, 14));
    DemandeCourriel courriel = courrielEnvoye();
    assertThat(courriel.type()).isEqualTo(TypeCourriel.ACTIVATION);
    assertThat(courriel.destinataire()).isEqualTo("paul@sji.cm");
    String lien = (String) courriel.variables().get("lien");
    assertThat(lien).startsWith("http://localhost:5173/app/activation?jeton=");
    assertThat(JetonsAleatoires.empreinte(lien.substring(lien.indexOf('=') + 1)))
        .isEqualTo(jeton.getEmpreinte());
    assertThat(courriel.variables())
        .containsEntry("dateLimite", "8 décembre 2026 à 10 h 14")
        .containsEntry("nomEcole", "Saint Jean Ingénieur")
        .containsEntry("doubleAuthentification", true);
    assertThat(liens.aUnLienValide(paul)).isTrue();
  }

  @Test
  void unNouveauLienAnnuleLesPrecedents() {
    Utilisateur admin = compte(null);

    liens.emettre(admin);
    liens.emettre(admin);

    assertThat(enBase).hasSize(2);
    assertThat(enBase.get(0).isUtilise()).isTrue();
    assertThat(enBase.get(1).isUtilise()).isFalse();
  }

  @Test
  void unLienExpireNEstPlusValable() {
    Utilisateur admin = compte(null);
    liens.emettre(admin);

    horloge.avancer(Duration.ofHours(72));

    assertThat(liens.aUnLienValide(admin)).isFalse();
  }
}
