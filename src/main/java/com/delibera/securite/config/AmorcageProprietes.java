package com.delibera.securite.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Premier administrateur de la plateforme, créé au démarrage s'il n'en existe aucun (décision
 * 0003). Variables {@code DELIBERA_ADMIN_EMAIL}, {@code DELIBERA_ADMIN_PRENOM} et
 * {@code DELIBERA_ADMIN_NOM} ; aucun mot de passe : le compte s'active par un lien de 72 h.
 */
@ConfigurationProperties(prefix = "delibera.amorcage")
public record AmorcageProprietes(String email, String prenom, String nom) {}
