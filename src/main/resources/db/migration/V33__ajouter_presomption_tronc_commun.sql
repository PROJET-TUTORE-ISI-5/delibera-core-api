-- Décision 0042 : à l'entrée d'une filière, tous les niveaux précédents du cycle sont réputés
-- acquis. Réglage du jeu de paramètres ; les jeux existants gardent le calcul d'avant.
alter table parametre_deliberation
    add column presumer_tronc_commun boolean not null default false;
