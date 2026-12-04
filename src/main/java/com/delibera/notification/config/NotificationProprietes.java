package com.delibera.notification.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres de l'envoi des courriels (M10), lus depuis {@code delibera.notification.*}.
 *
 * @param expediteur adresse d'expédition ({@code DELIBERA_MAIL_EXPEDITEUR})
 * @param intervalle période de la tâche d'envoi (30 s)
 * @param delaisNouvelleTentative délai avant chaque nouvelle tentative après un échec (1, 5 puis
 *     15 min) ; une fois épuisés, le courriel est abandonné
 * @param tailleLot nombre de courriels envoyés au plus par passage de la tâche
 * @param envoiActif {@code false} pour suspendre la tâche (tests)
 */
@Validated
@ConfigurationProperties(prefix = "delibera.notification")
public record NotificationProprietes(
    @NotBlank String expediteur,
    @DefaultValue("30s") Duration intervalle,
    @NotEmpty @DefaultValue({"1m", "5m", "15m"}) List<Duration> delaisNouvelleTentative,
    @Positive @DefaultValue("20") int tailleLot,
    @DefaultValue("true") boolean envoiActif) {}
