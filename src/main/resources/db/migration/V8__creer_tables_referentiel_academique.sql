-- M3 – Référentiel : reste de CU01 (années, semestres, sessions, filières, spécialités, classes,
-- catalogue des UE et des EC, maquettes). Même modèle que V7 : codes uniques dans l'école, clés
-- étrangères composées (id, ecole_id) pour qu'un objet relié appartienne à la même école (OCL
-- memeEcole). Les tables d'association n'ont pas d'ecole_id : le service ne relie que des objets
-- lus à travers le filtre d'isolation.

create sequence annee_academique_seq start with 1 increment by 50;

create table annee_academique (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code       varchar(20)  not null,
  date_debut date         not null,
  date_fin   date         not null,
  statut     varchar(20)  not null,
  constraint pk_annee_academique primary key (id),
  constraint fk_annee_academique_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_annee_academique_ecole_code unique (ecole_id, code),
  constraint uk_annee_academique_id_ecole unique (id, ecole_id),
  constraint ck_annee_academique_dates check (date_debut < date_fin),
  constraint ck_annee_academique_statut
    check (statut in ('EN_PREPARATION', 'OUVERTE', 'CLOTUREE', 'ARCHIVEE'))
);

create sequence semestre_seq start with 1 increment by 50;

create table semestre (
  id                   bigint       not null,
  verrou               integer      not null,
  cree_le              timestamp(6) not null,
  modifie_le           timestamp(6) not null,
  ecole_id             bigint       not null,
  annee_academique_id  bigint       not null,
  libelle              varchar(100) not null,
  rang                 integer      not null,
  constraint pk_semestre primary key (id),
  constraint fk_semestre_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_semestre_id_ecole unique (id, ecole_id),
  constraint fk_semestre_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint uk_semestre_annee_rang unique (annee_academique_id, rang),
  constraint ck_semestre_rang check (rang > 0)
);

create sequence session_evaluation_seq start with 1 increment by 50;

create table session_evaluation (
  id                   bigint       not null,
  verrou               integer      not null,
  cree_le              timestamp(6) not null,
  modifie_le           timestamp(6) not null,
  ecole_id             bigint       not null,
  annee_academique_id  bigint       not null,
  type                 varchar(20)  not null,
  date_debut           date         not null,
  date_fin             date         not null,
  constraint pk_session_evaluation primary key (id),
  constraint fk_session_evaluation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_session_evaluation_id_ecole unique (id, ecole_id),
  constraint fk_session_evaluation_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  -- Une session de chaque type par année (ReferentielService.session(anneeId, type)).
  constraint uk_session_evaluation_annee_type unique (annee_academique_id, type),
  constraint ck_session_evaluation_dates check (date_debut <= date_fin),
  constraint ck_session_evaluation_type check (type in ('NORMALE', 'RATTRAPAGE'))
);

create sequence filiere_seq start with 1 increment by 50;

create table filiere (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code       varchar(20)  not null,
  libelle    varchar(150) not null,
  cycle_id   bigint       not null,
  constraint pk_filiere primary key (id),
  constraint fk_filiere_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_filiere_ecole_code unique (ecole_id, code),
  constraint uk_filiere_id_ecole unique (id, ecole_id),
  constraint fk_filiere_cycle foreign key (cycle_id, ecole_id) references cycle (id, ecole_id)
);

create index ix_filiere_cycle on filiere (cycle_id);

-- Niveaux couverts par une filière (1..*), tous du cycle de la filière (contrôlé par le service).
create table filiere_niveau (
  filiere_id bigint not null,
  niveau_id  bigint not null,
  constraint pk_filiere_niveau primary key (filiere_id, niveau_id),
  constraint fk_filiere_niveau_filiere foreign key (filiere_id) references filiere (id),
  constraint fk_filiere_niveau_niveau foreign key (niveau_id) references niveau (id)
);

create index ix_filiere_niveau_niveau on filiere_niveau (niveau_id);

create sequence specialite_seq start with 1 increment by 50;

create table specialite (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code       varchar(20)  not null,
  libelle    varchar(150) not null,
  filiere_id bigint       not null,
  constraint pk_specialite primary key (id),
  constraint fk_specialite_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_specialite_ecole_code unique (ecole_id, code),
  constraint uk_specialite_id_ecole unique (id, ecole_id),
  constraint fk_specialite_filiere foreign key (filiere_id, ecole_id)
    references filiere (id, ecole_id)
);

create index ix_specialite_filiere on specialite (filiere_id);

create sequence classe_seq start with 1 increment by 50;

create table classe (
  id                   bigint       not null,
  verrou               integer      not null,
  cree_le              timestamp(6) not null,
  modifie_le           timestamp(6) not null,
  ecole_id             bigint       not null,
  libelle              varchar(150) not null,
  annee_academique_id  bigint       not null,
  niveau_id            bigint       not null,
  filiere_id           bigint       not null,
  specialite_id        bigint,
  constraint pk_classe primary key (id),
  constraint fk_classe_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_classe_id_ecole unique (id, ecole_id),
  constraint uk_classe_annee_libelle unique (annee_academique_id, libelle),
  constraint fk_classe_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint fk_classe_niveau foreign key (niveau_id, ecole_id) references niveau (id, ecole_id),
  constraint fk_classe_filiere foreign key (filiere_id, ecole_id)
    references filiere (id, ecole_id),
  constraint fk_classe_specialite foreign key (specialite_id, ecole_id)
    references specialite (id, ecole_id)
);

create index ix_classe_niveau on classe (niveau_id);
create index ix_classe_filiere on classe (filiere_id);
create index ix_classe_specialite on classe (specialite_id);

create sequence ue_seq start with 1 increment by 50;

create table ue (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code_ue    varchar(20)  not null,
  libelle    varchar(150) not null,
  constraint pk_ue primary key (id),
  constraint fk_ue_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_ue_ecole_code unique (ecole_id, code_ue),
  constraint uk_ue_id_ecole unique (id, ecole_id)
);

create sequence ec_seq start with 1 increment by 50;

create table ec (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code_ec    varchar(20)  not null,
  libelle    varchar(150) not null,
  constraint pk_ec primary key (id),
  constraint fk_ec_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_ec_ecole_code unique (ecole_id, code_ec),
  constraint uk_ec_id_ecole unique (id, ecole_id)
);

create sequence maquette_ue_seq start with 1 increment by 50;

create table maquette_ue (
  id          bigint       not null,
  verrou      integer      not null,
  cree_le     timestamp(6) not null,
  modifie_le  timestamp(6) not null,
  ecole_id    bigint       not null,
  ue_id       bigint       not null,
  niveau_id   bigint       not null,
  semestre_id bigint       not null,
  obligatoire boolean      not null,
  -- Les crédits ne sont pas stockés : somme des crédits des enseignements (SPEC, section 5).
  constraint pk_maquette_ue primary key (id),
  constraint fk_maquette_ue_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_maquette_ue_id_ecole unique (id, ecole_id),
  constraint fk_maquette_ue_ue foreign key (ue_id, ecole_id) references ue (id, ecole_id),
  constraint fk_maquette_ue_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_maquette_ue_semestre foreign key (semestre_id, ecole_id)
    references semestre (id, ecole_id),
  constraint uk_maquette_ue unique (ue_id, niveau_id, semestre_id)
);

create index ix_maquette_ue_niveau on maquette_ue (niveau_id);
create index ix_maquette_ue_semestre on maquette_ue (semestre_id);

create table maquette_ue_filiere (
  maquette_ue_id bigint not null,
  filiere_id     bigint not null,
  constraint pk_maquette_ue_filiere primary key (maquette_ue_id, filiere_id),
  constraint fk_maquette_ue_filiere_maquette foreign key (maquette_ue_id)
    references maquette_ue (id),
  constraint fk_maquette_ue_filiere_filiere foreign key (filiere_id) references filiere (id)
);

create index ix_maquette_ue_filiere_filiere on maquette_ue_filiere (filiere_id);

create table maquette_ue_specialite (
  maquette_ue_id bigint not null,
  specialite_id  bigint not null,
  constraint pk_maquette_ue_specialite primary key (maquette_ue_id, specialite_id),
  constraint fk_maquette_ue_specialite_maquette foreign key (maquette_ue_id)
    references maquette_ue (id),
  constraint fk_maquette_ue_specialite_specialite foreign key (specialite_id)
    references specialite (id)
);

create index ix_maquette_ue_specialite_specialite on maquette_ue_specialite (specialite_id);

create sequence enseignement_seq start with 1 increment by 50;

create table enseignement (
  id             bigint       not null,
  verrou         integer      not null,
  cree_le        timestamp(6) not null,
  modifie_le     timestamp(6) not null,
  ecole_id       bigint       not null,
  maquette_ue_id bigint       not null,
  ec_id          bigint       not null,
  credits        integer      not null,
  constraint pk_enseignement primary key (id),
  constraint fk_enseignement_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_enseignement_id_ecole unique (id, ecole_id),
  constraint fk_enseignement_maquette foreign key (maquette_ue_id, ecole_id)
    references maquette_ue (id, ecole_id),
  constraint fk_enseignement_ec foreign key (ec_id, ecole_id) references ec (id, ecole_id),
  -- Un EC au plus une fois par MaquetteUE.
  constraint uk_enseignement_maquette_ec unique (maquette_ue_id, ec_id),
  constraint ck_enseignement_credits check (credits > 0)
);

create index ix_enseignement_ec on enseignement (ec_id);

create sequence type_evaluation_seq start with 1 increment by 50;

create table type_evaluation (
  id              bigint        not null,
  verrou          integer       not null,
  cree_le         timestamp(6)  not null,
  modifie_le      timestamp(6)  not null,
  ecole_id        bigint        not null,
  enseignement_id bigint        not null,
  nature          varchar(10)   not null,
  libelle         varchar(100)  not null,
  pourcentage     numeric(5, 2) not null,
  constraint pk_type_evaluation primary key (id),
  constraint fk_type_evaluation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_type_evaluation_id_ecole unique (id, ecole_id),
  constraint fk_type_evaluation_enseignement foreign key (enseignement_id, ecole_id)
    references enseignement (id, ecole_id),
  constraint uk_type_evaluation_enseignement_libelle unique (enseignement_id, libelle),
  constraint ck_type_evaluation_nature check (nature in ('CC', 'TP', 'SN', 'RAT')),
  constraint ck_type_evaluation_pourcentage check (pourcentage > 0 and pourcentage <= 100)
);
