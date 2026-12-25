-- Décision 0041 : paramètres et règles figés à l'ouverture de la séance, plus au premier
-- lancement. Verrou du jeu retenu au dernier lancement, pour repérer une modification sur place.
alter table deliberation add column parametres_verrou integer;

update deliberation d set parametres_verrou = p.verrou
from parametre_deliberation p
where p.id = d.parametre_deliberation_id;
