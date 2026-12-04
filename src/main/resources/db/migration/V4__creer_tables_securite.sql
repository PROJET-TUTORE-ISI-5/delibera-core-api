-- M1 – Sécurité et accès : comptes, rôles, permissions, affectations, jetons et sessions.
-- Toutes ces tables ont une école facultative (administrateur de la plateforme, rôles prédéfinis) :
-- le filtre d'isolation ne s'y applique pas, chaque requête filtre l'école explicitement.

create sequence utilisateur_seq start with 1 increment by 50;
create sequence permission_seq start with 1 increment by 50;
create sequence role_seq start with 1 increment by 50;
create sequence affectation_role_seq start with 1 increment by 50;
create sequence jeton_utilisateur_seq start with 1 increment by 50;
create sequence session_utilisateur_seq start with 1 increment by 50;

create table utilisateur (
  id                             bigint       not null,
  verrou                         integer      not null,
  cree_le                        timestamp(6) not null,
  modifie_le                     timestamp(6) not null,
  email                          varchar(254) not null,
  nom                            varchar(100) not null,
  prenom                         varchar(100) not null,
  mot_de_passe_hache             varchar(100),
  actif                          boolean      not null,
  doit_changer_mot_de_passe      boolean      not null,
  nb_echecs                      integer      not null,
  verrouille_jusqua              timestamp(6),
  derniere_connexion             timestamp(6),
  secret_totp_chiffre            varchar(255),
  secret_totp_en_attente_chiffre varchar(255),
  totp_enregistre_le             timestamp(6),
  mot_de_passe_modifie_le        timestamp(6),
  -- Nul pour l'administrateur de la plateforme.
  ecole_id                       bigint,
  constraint pk_utilisateur primary key (id),
  constraint fk_utilisateur_ecole foreign key (ecole_id) references ecole (id),
  -- Décision 0006 : e-mail unique sur toute la plateforme, enregistré en minuscules.
  constraint ck_utilisateur_email_minuscules check (email = lower(email)),
  constraint ck_utilisateur_nb_echecs check (nb_echecs >= 0)
);
create unique index uk_utilisateur_email on utilisateur (lower(email));
create index ix_utilisateur_ecole on utilisateur (ecole_id);

create table permission (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  code       varchar(40)  not null,
  libelle    varchar(150) not null,
  module     varchar(3)   not null,
  constraint pk_permission primary key (id),
  constraint uk_permission_code unique (code)
);

create table role (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  code       varchar(40)  not null,
  libelle    varchar(100) not null,
  predefini  boolean      not null,
  -- Nul pour les rôles prédéfinis, qui n'appartiennent à aucune école.
  ecole_id   bigint,
  constraint pk_role primary key (id),
  constraint fk_role_ecole foreign key (ecole_id) references ecole (id),
  -- Code unique dans l'école, ou parmi les rôles prédéfinis (école nulle).
  constraint uk_role_ecole_code unique nulls not distinct (ecole_id, code),
  constraint ck_role_predefini check (predefini = (ecole_id is null))
);

create table role_permission (
  role_id       bigint not null,
  permission_id bigint not null,
  constraint pk_role_permission primary key (role_id, permission_id),
  constraint fk_role_permission_role foreign key (role_id) references role (id) on delete cascade,
  constraint fk_role_permission_permission foreign key (permission_id) references permission (id)
);

create table affectation_role (
  id             bigint       not null,
  verrou         integer      not null,
  cree_le        timestamp(6) not null,
  modifie_le     timestamp(6) not null,
  utilisateur_id bigint       not null,
  role_id        bigint       not null,
  type_perimetre varchar(10)  not null,
  -- Cycle ou niveau (M3) ; pas de clé étrangère, la colonne vise l'une ou l'autre table (0002).
  perimetre_id   bigint,
  date_debut     date         not null,
  date_fin       date,
  constraint pk_affectation_role primary key (id),
  constraint fk_affectation_role_utilisateur foreign key (utilisateur_id) references utilisateur (id),
  constraint fk_affectation_role_role foreign key (role_id) references role (id),
  constraint ck_affectation_role_type check (type_perimetre in ('ECOLE', 'CYCLE', 'NIVEAU')),
  constraint ck_affectation_role_perimetre check ((type_perimetre = 'ECOLE') = (perimetre_id is null)),
  constraint ck_affectation_role_dates check (date_fin is null or date_fin >= date_debut)
);
create index ix_affectation_role_utilisateur on affectation_role (utilisateur_id);
create index ix_affectation_role_role on affectation_role (role_id);

create table jeton_utilisateur (
  id             bigint       not null,
  verrou         integer      not null,
  cree_le        timestamp(6) not null,
  modifie_le     timestamp(6) not null,
  utilisateur_id bigint       not null,
  type           varchar(20)  not null,
  -- SHA-256 en hexadécimal ; le jeton en clair n'est jamais stocké.
  empreinte      varchar(64)  not null,
  expire_le      timestamp(6) not null,
  utilise        boolean      not null,
  constraint pk_jeton_utilisateur primary key (id),
  constraint fk_jeton_utilisateur_utilisateur foreign key (utilisateur_id) references utilisateur (id),
  constraint uk_jeton_utilisateur_empreinte unique (empreinte),
  constraint ck_jeton_utilisateur_type check (type in ('ACTIVATION', 'REINITIALISATION', 'ETAPE_CONNEXION'))
);
create index ix_jeton_utilisateur_utilisateur on jeton_utilisateur (utilisateur_id, type);

create table session_utilisateur (
  id                              bigint       not null,
  verrou                          integer      not null,
  cree_le                         timestamp(6) not null,
  modifie_le                      timestamp(6) not null,
  utilisateur_id                  bigint       not null,
  empreinte_jeton_renouvellement  varchar(64)  not null,
  empreinte_jeton_precedent       varchar(64),
  renouvelee_le                   timestamp(6),
  ouverte_le                      timestamp(6) not null,
  derniere_activite               timestamp(6) not null,
  adresse_ip                      varchar(45),
  appareil                        varchar(255),
  revoquee                        boolean      not null,
  constraint pk_session_utilisateur primary key (id),
  constraint fk_session_utilisateur_utilisateur foreign key (utilisateur_id) references utilisateur (id),
  constraint uk_session_utilisateur_empreinte unique (empreinte_jeton_renouvellement)
);
create index ix_session_utilisateur_utilisateur on session_utilisateur (utilisateur_id);
create index ix_session_utilisateur_precedent on session_utilisateur (empreinte_jeton_precedent);
