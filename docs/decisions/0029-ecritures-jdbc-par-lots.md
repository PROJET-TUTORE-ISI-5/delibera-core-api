# 0029 – Écritures JDBC par lots de 500, INSERT réécrits

- **Date** : 21/12/2026
- **Modules** : configuration commune ; M6 Calcul, M7 Délibération (pré-délibération)
- **Statut** : acceptée (validée le 21/12/2026)
- **Complète** : décision 0018 (piste « regroupement JDBC à vérifier »)

## Contexte

La décision 0018 mesurait la pré-délibération de 500 étudiants à 32 s (objectif BNF06 : 30 s) et soupçonnait que les insertions n'étaient pas regroupées en lots JDBC malgré `hibernate.jdbc.batch_size: 50`.

## Diagnostic

Mesures sur `PerformanceCalculIntegrationTest` (500 étudiants, 25 654 lignes insérées, PostgreSQL sous Testcontainers, Docker Desktop sous Windows) :

| Configuration | Pré-délibération |
| --- | --- |
| Lots de 50 (avant) | 31 s |
| Lots de 50, INSERT réécrits | 31 s |
| Lots de 500 | 18 s |
| Lots de 500, INSERT réécrits (retenu) | 14,5 s |

- **Le regroupement fonctionnait déjà.** Les statistiques Hibernate comptent environ 600 requêtes préparées pour 25 654 insertions. Le calcul lui-même ne prend qu'environ 0,7 s.
- **Le coût vient des allers-retours avec la base.** Un profil Java Flight Recorder montre le fil principal surtout en attente de réponses de la base pendant l'exécution des lots, avec des attentes d'environ 50 ms. Le temps baisse avec la taille des lots, pas avec la réécriture seule.

## Décision

1. `hibernate.jdbc.batch_size: 500` (au lieu de 50).
2. Option du pilote PostgreSQL `reWriteBatchedInserts=true` (`spring.datasource.hikari.data-source-properties`) : un lot d'INSERT devient une requête multi-lignes.
3. Le test de performance garde son seuil de 40 s (décision 0018), pour laisser à la CI une marge plus large ; l'objectif du SPEC reste 30 s.
4. M7 garde ses lots de 50 étudiants (A1) : ce sont des lots d'étudiants, pas des lots JDBC.

## Conséquences

- La réécriture ne concerne que les INSERT. Les UPDATE (verrou optimiste) et leurs contrôles de lignes modifiées ne changent pas.
- Avec la réécriture, le pilote ne renvoie pas le nombre de lignes de chaque INSERT d'un lot. Hibernate l'accepte pour les insertions.
- Mesures prises sur le poste de développement : à confirmer sur l'instance de production, où la base est sur le même hôte.

## Alternatives écartées

- **Vider le contexte de persistance entre les lots** (`flush` et `clear`) : le temps par lot ne croît pas avec le nombre d'entités gérées, donc rien à gagner ; et vider le contexte détacherait des entités encore utilisées par M7.
- **COPY ou JDBC direct** : plus rapide, mais court-circuite les entités et les contrôles de JPA pour un gain qui n'est plus nécessaire.
