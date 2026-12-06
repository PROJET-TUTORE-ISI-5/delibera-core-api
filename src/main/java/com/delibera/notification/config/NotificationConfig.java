package com.delibera.notification.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active les tâches planifiées : envoi des courriels de la file (M10). */
@Configuration
@EnableScheduling
class NotificationConfig {}
