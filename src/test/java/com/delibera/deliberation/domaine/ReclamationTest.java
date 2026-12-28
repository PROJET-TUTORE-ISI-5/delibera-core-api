package com.delibera.deliberation.domaine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.delibera.importation.domaine.InscriptionAnnuelle;
import com.delibera.regles.domaine.ParametreDeliberation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Clôture d'une réclamation acceptée : réouverture postérieure au dépôt, jour de l'école. */
class ReclamationTest {

  private static final ZoneId DOUALA = ZoneId.of("Africa/Douala");

  private final Deliberation deliberation = mock(Deliberation.class);

  private Reclamation deposeeLe(LocalDate jourEcole) {
    ParametreDeliberation parametres = mock(ParametreDeliberation.class);
    when(parametres.getDelaiReclamationJours()).thenReturn(15);
    when(deliberation.estPubliee()).thenReturn(true);
    when(deliberation.getParametres()).thenReturn(parametres);
    when(deliberation.getDatePublication()).thenReturn(jourEcole);
    return new Reclamation("REC-2026-2027-0001", deliberation, mock(InscriptionAnnuelle.class),
        null, "Note", "Copie à revoir", jourEcole, 7L, LocalDateTime.of(2027, 2, 3, 23, 30));
  }

  private void rouverteEtCloturee(LocalDateTime reouvertureUtc, LocalDateTime clotureUtc) {
    when(deliberation.getStatut()).thenReturn(StatutDeliberation.CLOTUREE);
    when(deliberation.getDateReouverture()).thenReturn(reouvertureUtc);
    when(deliberation.getDateCloture()).thenReturn(clotureUtc);
  }

  @Test
  void uneReouvertureJusteApresMinuitALEcoleSuitLeDepotDuMemeJour() {
    // Étant donné un dépôt le 4 février à Douala, à 00 h 30 (23 h 30 UTC la veille)
    Reclamation reclamation = deposeeLe(LocalDate.of(2027, 2, 4));
    // Quand la délibération est rouverte à 00 h 40 à Douala, puis clôturée
    rouverteEtCloturee(LocalDateTime.of(2027, 2, 3, 23, 40), LocalDateTime.of(2027, 2, 3, 23, 50));

    // Alors la réclamation s'accepte : la réouverture suit bien le dépôt
    reclamation.cloturer(StatutReclamation.ACCEPTEE, "Note corrigée",
        LocalDateTime.of(2027, 2, 3, 23, 55), DOUALA);
    assertThat(reclamation.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
  }

  @Test
  void uneReouvertureAnterieureAuJourDuDepotNeCorrigePasLaReclamation() {
    Reclamation reclamation = deposeeLe(LocalDate.of(2027, 2, 4));
    // Réouverture le 3 février à 22 h à Douala (21 h UTC), avant le jour du dépôt
    rouverteEtCloturee(LocalDateTime.of(2027, 2, 3, 21, 0), LocalDateTime.of(2027, 2, 3, 23, 50));

    assertThatThrownBy(() -> reclamation.cloturer(StatutReclamation.ACCEPTEE, "Note corrigée",
        LocalDateTime.of(2027, 2, 3, 23, 55), DOUALA))
        .hasFieldOrPropertyWithValue("code", Reclamation.RECLAMATION_INVALIDE);
  }
}
