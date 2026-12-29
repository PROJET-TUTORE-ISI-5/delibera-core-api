/**
 * M10 – Portail étudiant (décision 0048) : comptes des étudiants, ouverts par un code d'activation
 * distribué par l'école, puis consultation de leurs résultats publiés.
 *
 * <p>Un jeton étudiant ne sert que sur {@code /api/v1/etudiant/**} ; les routes du personnel le
 * refusent, et inversement (filtre de session du module M1).
 */
package com.delibera.portail;
