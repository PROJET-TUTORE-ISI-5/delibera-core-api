-- Note de rattrapage sur un EC déjà acquis en session normale (décision 0032) : signalée au
-- gestionnaire, qui la garde (confirmation) ou l'exclut (note désactivée, sans remplaçante).

alter table note add column rattrapage_confirme boolean not null default false;
