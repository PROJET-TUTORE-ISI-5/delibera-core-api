-- M5 – Import, lot 5b : saisie manuelle d'une note (décision 0009). La permission NOTE_SAISIR
-- est accordée au gestionnaire académique prédéfini ; la saisie d'une note RAT reste soumise à
-- RATTRAPAGE_SAISIR.

insert into permission (id, verrou, cree_le, modifie_le, code, libelle, module)
values (nextval('permission_seq'), 0, now(), now(), 'NOTE_SAISIR',
  'Saisir et corriger une note à la main', 'M5');

insert into role_permission (role_id, permission_id)
select r.id, p.id
from role r
join permission p on p.code = 'NOTE_SAISIR'
where r.code = 'GESTIONNAIRE_ACADEMIQUE' and r.ecole_id is null
on conflict do nothing;
