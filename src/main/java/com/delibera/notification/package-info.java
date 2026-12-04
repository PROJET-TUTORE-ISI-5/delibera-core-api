/**
 * M10 – Notifications.
 *
 * <p>Envoi asynchrone des courriels, nouvelle tentative en cas d'échec.
 *
 * <p>Classe principale : Courriel, la file d'envoi (décision 0005). Cas d'utilisation couverts :
 * CU12, CU17, CU18.
 *
 * <p>Organisation interne : {@code web} (contrôleurs REST et DTO), {@code service} (transactions
 * et règles métier), {@code domaine} (entités JPA), {@code depot} (dépôts Spring Data). Les
 * entités ne sortent jamais de la couche service. Les autres modules n'utilisent que les
 * interfaces de service de ce module.
 *
 * <p>Spécifications détaillées : {@code SPEC.md} dans ce dossier.
 */
package com.delibera.notification;
