-- M1 – Les 18 permissions (cahier d'analyse §3.5) et les quatre rôles prédéfinis (SPEC M1,
-- section 3 ; décision 0006 : membre et président du jury ne sont pas des rôles).
-- Les libellés sont provisoires : à aligner sur l'écran Figma « Rôles et permissions ».

insert into permission (id, verrou, cree_le, modifie_le, code, libelle, module)
select nextval('permission_seq'), 0, now(), now(), code, libelle, module
from (values
  (1,  'ECOLE_GERER',           'Gérer les écoles clientes',                         'M2'),
  (2,  'REFERENTIEL_GERER',     'Gérer le référentiel et les maquettes',             'M3'),
  (3,  'REGLE_GERER',           'Gérer les règles de passage',                       'M4'),
  (4,  'PARAM_GERER',           'Gérer les paramètres de délibération et de l''école', 'M4'),
  (5,  'UTILISATEUR_GERER',     'Gérer les utilisateurs',                            'M1'),
  (6,  'ROLE_GERER',            'Gérer les rôles et les permissions',                'M1'),
  (7,  'JURY_CONSTITUER',       'Constituer les jurys',                              'M7'),
  (8,  'DONNEES_IMPORTER',      'Importer les notes et les étudiants',               'M5'),
  (9,  'PREDELIB_LANCER',       'Lancer la pré-délibération',                        'M7'),
  (10, 'RATTRAPAGE_SAISIR',     'Saisir les notes de rattrapage',                    'M5'),
  (11, 'DOSSIER_CONSULTER',     'Consulter les dossiers des étudiants',              'M7'),
  (12, 'DOSSIER_STATUER',       'Statuer sur les dossiers en séance',                'M7'),
  (13, 'DELIB_VALIDER',         'Valider et clôturer une délibération',              'M7'),
  (14, 'PV_GENERER',            'Générer et signer les procès-verbaux',              'M8'),
  (15, 'RECLAMATION_TRAITER',   'Traiter les réclamations',                          'M7'),
  (16, 'REOUVERTURE_AUTORISER', 'Autoriser la réouverture d''une délibération',      'M7'),
  (17, 'STATS_CONSULTER',       'Consulter les statistiques',                        'M8'),
  (18, 'AUDIT_CONSULTER',       'Consulter le journal d''audit',                     'M9')
) as p(ordre, code, libelle, module)
order by ordre;

insert into role (id, verrou, cree_le, modifie_le, code, libelle, predefini, ecole_id)
select nextval('role_seq'), 0, now(), now(), code, libelle, true, null
from (values
  (1, 'ADMIN_PLATEFORME',        'Administrateur de la plateforme'),
  (2, 'ADMIN_ECOLE',             'Administrateur d''école'),
  (3, 'GESTIONNAIRE_ACADEMIQUE', 'Gestionnaire académique'),
  (4, 'AUDITEUR',                'Auditeur')
) as r(ordre, code, libelle)
order by ordre;

insert into role_permission (role_id, permission_id)
select r.id, p.id
from (values
  ('ADMIN_PLATEFORME',        'ECOLE_GERER'),
  ('ADMIN_ECOLE',             'REFERENTIEL_GERER'),
  ('ADMIN_ECOLE',             'PARAM_GERER'),
  ('ADMIN_ECOLE',             'UTILISATEUR_GERER'),
  ('ADMIN_ECOLE',             'ROLE_GERER'),
  ('ADMIN_ECOLE',             'JURY_CONSTITUER'),
  ('ADMIN_ECOLE',             'STATS_CONSULTER'),
  ('ADMIN_ECOLE',             'AUDIT_CONSULTER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'REGLE_GERER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'DONNEES_IMPORTER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'PREDELIB_LANCER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'RATTRAPAGE_SAISIR'),
  ('GESTIONNAIRE_ACADEMIQUE', 'DOSSIER_CONSULTER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'PV_GENERER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'RECLAMATION_TRAITER'),
  ('GESTIONNAIRE_ACADEMIQUE', 'STATS_CONSULTER'),
  ('AUDITEUR',                'DOSSIER_CONSULTER'),
  ('AUDITEUR',                'STATS_CONSULTER'),
  ('AUDITEUR',                'AUDIT_CONSULTER')
) as rp(role_code, permission_code)
join role r on r.code = rp.role_code and r.ecole_id is null
join permission p on p.code = rp.permission_code;
