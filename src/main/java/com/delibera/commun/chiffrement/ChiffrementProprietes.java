package com.delibera.commun.chiffrement;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Paramètres du chiffrement des données sensibles stockées en base, lus depuis
 * {@code delibera.chiffrement.*}.
 *
 * @param cle clé AES-256 : 32 octets encodés en base64, fournie par la variable d'environnement
 *     {@code DELIBERA_CLE_CHIFFREMENT}. Sans clé, l'API démarre, mais tout chiffrement échoue.
 */
@ConfigurationProperties(prefix = "delibera.chiffrement")
public record ChiffrementProprietes(String cle) {}
