package com.delibera.securite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.delibera.audit.service.AuditService;
import com.delibera.ecole.service.EcoleService;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.securite.domaine.SessionUtilisateur;
import com.delibera.securite.domaine.Utilisateur;
import com.delibera.securite.repository.SessionUtilisateurRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** Changement d'école de la session (décision 0044). */
class ChangementEcoleServiceImplTest {

  private static final Instant T0 = Instant.parse("2026-12-28T09:00:00Z");
  private static final LocalDateTime MAINTENANT = LocalDateTime.ofInstant(T0, ZoneOffset.UTC);

  private EcoleService ecoles;
  private EmetteurJetonAcces emetteur;
  private AuditService audit;
  private ChangementEcoleServiceImpl service;
  private Utilisateur paul;
  private SessionUtilisateur session;

  @BeforeEach
  void preparer() {
    ecoles = mock(EcoleService.class);
    for (long id : new long[] {7L, 8L}) {
      when(ecoles.estActive(id)).thenReturn(true);
      when(ecoles.infos(id)).thenReturn(Optional.of(new InfosEcole(id, "École " + id,
          "E" + id, "Africa/Douala", true, false)));
    }
    paul = new Utilisateur("paul@sji.cm", "Paul", "Mbida", 7L);
    ReflectionTestUtils.setField(paul, "id", 1L);
    paul.inviter(8L, MAINTENANT);
    session = new SessionUtilisateur(paul, "empreinte", MAINTENANT, null, null);
    ReflectionTestUtils.setField(session, "id", 10L);
    SessionUtilisateurRepository sessions = mock(SessionUtilisateurRepository.class);
    when(sessions.findById(10L)).thenReturn(Optional.of(session));
    emetteur = mock(EmetteurJetonAcces.class);
    when(emetteur.emettre(any(), any(), any()))
        .thenAnswer(i -> new EmetteurJetonAcces.JetonAcces(
            "jwt-" + ((SessionUtilisateur) i.getArgument(1)).getEcoleId(), 900));
    audit = mock(AuditService.class);
    service = new ChangementEcoleServiceImpl(sessions, ecoles, emetteur, audit,
        ProprietesDeTest.SECURITE, Clock.fixed(T0, ZoneOffset.UTC));
  }

  @Test
  void uneInvitationNonAccepteeNeDonnePasAccesALEcole() {
    assertThatThrownBy(() -> service.changer(1L, 10L, 8L))
        .extracting("code").isEqualTo("ECOLE_INACCESSIBLE");
    assertThat(session.getEcoleId()).isEqualTo(7L);
  }

  @Test
  void changerDEcoleFaitTravaillerLaSessionAilleursEtJournaliseDansLesDeux() {
    paul.accepterInvitation(8L, MAINTENANT);

    EmetteurJetonAcces.JetonAcces jeton = service.changer(1L, 10L, 8L);

    assertThat(jeton.valeur()).isEqualTo("jwt-8");
    assertThat(session.getEcoleId()).isEqualTo(8L);
    assertThat(paul.getDerniereEcoleId()).isEqualTo(8L);
    verify(audit).journaliserPour(eq(1L), eq("ECOLE_QUITTEE"), anyString(), eq(1L), anyString());
    verify(audit).journaliserPour(eq(1L), eq("ECOLE_CHOISIE"), anyString(), eq(1L), anyString());
  }

  @Test
  void uneEcoleSuspendueOuLaSessionDUnAutreCompteSontRefusees() {
    paul.accepterInvitation(8L, MAINTENANT);
    when(ecoles.estActive(8L)).thenReturn(false);

    assertThatThrownBy(() -> service.changer(1L, 10L, 8L))
        .extracting("code").isEqualTo("ECOLE_INACCESSIBLE");
    assertThatThrownBy(() -> service.changer(2L, 10L, 7L))
        .extracting("code").isEqualTo("SESSION_REVOQUEE");
  }

  @Test
  void rechoisirLEcoleActiveNeJournaliseRien() {
    assertThat(service.changer(1L, 10L, 7L).valeur()).isEqualTo("jwt-7");
    verify(audit, never()).journaliserPour(any(), anyString(), anyString(), any(), anyString());
  }
}
