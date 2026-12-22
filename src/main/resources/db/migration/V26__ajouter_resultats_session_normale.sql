-- Statistiques « UE et rattrapage » (décision 0031) : ce que la situation aurait été sans les
-- notes de rattrapage, figé au calcul (pré-délibération, recalcul). Nul pour une situation
-- calculée avant cette migration : les statistiques ne la comptent pas dans l'avant/après.

alter table situation_academique add column credits_annuels_session_normale integer;

alter table resultat_ue add column valide_session_normale boolean;
alter table resultat_ue add column presentee_rattrapage boolean;
