-- Décision 0040 : crédits réputés acquis ajoutés au cumul.
-- Réglage du jeu de paramètres (figé avec lui au lancement de la pré-délibération) ;
-- les jeux existants gardent le calcul d'avant.
alter table parametre_deliberation
    add column presumer_credits_anterieurs boolean not null default false;

-- Part des crédits cumulés d'une situation réputée acquise ; 0 pour les situations existantes.
alter table situation_academique
    add column credits_reputes integer not null default 0;
