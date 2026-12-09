-- M9 – CU11 : l'administrateur de la plateforme consulte le journal de la plateforme, c'est-à-dire
-- les entrées sans école (création et suspension d'écoles, connexions à la console). Décidé le
-- 09/12/2026 (question ouverte n° 4 du SPEC audit). Il ne voit toujours aucune donnée d'une école
-- (BNF13) : A8 limite cette permission aux cibles sans école, et la consultation filtre sur
-- ecole_id nul.
insert into role_permission (role_id, permission_id)
select r.id, p.id
from role r
join permission p on p.code = 'AUDIT_CONSULTER'
where r.code = 'ADMIN_PLATEFORME' and r.ecole_id is null
on conflict do nothing;
