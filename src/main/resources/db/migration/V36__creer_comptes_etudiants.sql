-- Décision 0048, portail étudiant, lot 1 : comptes étudiants ouverts par un code d'activation
-- (matricule + code), puis par un mot de passe choisi par l'étudiant.

insert into permission (id, verrou, cree_le, modifie_le, code, libelle, module)
values (nextval('permission_seq'), 0, now(), now(), 'ETUDIANT_ACCES_GERER',
  'Gérer les accès des étudiants au portail', 'M10');

insert into role_permission (role_id, permission_id)
select r.id, p.id
from role r
join permission p on p.code = 'ETUDIANT_ACCES_GERER'
where r.code = 'GESTIONNAIRE_ACADEMIQUE' and r.ecole_id is null
on conflict do nothing;

create sequence compte_etudiant_seq start with 1 increment by 50;
create table compte_etudiant (
  id                  bigint       not null,
  verrou              integer      not null,
  cree_le             timestamp(6) not null,
  modifie_le          timestamp(6) not null,
  ecole_id            bigint       not null,
  etudiant_id         bigint       not null,
  -- Nul tant que l'étudiant n'a pas choisi son mot de passe.
  mot_de_passe_hache  varchar(100),
  -- Empreinte SHA-256 du dernier code d'activation, effacée à son emploi.
  empreinte_code      varchar(64),
  code_expire_le      timestamp(6),
  code_emis_le        timestamp(6),
  code_emis_par       bigint,
  nb_echecs           integer      not null,
  verrouille_jusqua   timestamp(6),
  derniere_connexion  timestamp(6),
  constraint pk_compte_etudiant primary key (id),
  constraint fk_compte_etudiant_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_compte_etudiant_etudiant foreign key (etudiant_id, ecole_id)
    references etudiant (id, ecole_id),
  constraint fk_compte_etudiant_emis_par foreign key (code_emis_par) references utilisateur (id),
  constraint uk_compte_etudiant_etudiant unique (etudiant_id),
  constraint ck_compte_etudiant_code check ((empreinte_code is null) = (code_expire_le is null))
);

create sequence session_etudiant_seq start with 1 increment by 50;
create table session_etudiant (
  id                              bigint       not null,
  verrou                          integer      not null,
  cree_le                         timestamp(6) not null,
  modifie_le                      timestamp(6) not null,
  compte_etudiant_id              bigint       not null,
  ecole_id                        bigint       not null,
  empreinte_jeton_renouvellement  varchar(64)  not null,
  ouverte_le                      timestamp(6) not null,
  derniere_activite               timestamp(6) not null,
  revoquee                        boolean      not null,
  constraint pk_session_etudiant primary key (id),
  constraint fk_session_etudiant_compte foreign key (compte_etudiant_id)
    references compte_etudiant (id),
  constraint uk_session_etudiant_empreinte unique (empreinte_jeton_renouvellement)
);
create index ix_session_etudiant_compte on session_etudiant (compte_etudiant_id);
