-- M7 – Délibération, lot 1 : délibération, versions figées des paramètres et des règles.
--
-- Une délibération par année et par niveau dans l'école (décision 0019). Au premier lancement de
-- la pré-délibération, elle fige le jeu de paramètres et les règles applicables, dans leur
-- version (T09). Les situations de M6 lui sont rattachées (décision 0017 : clé étrangère ajoutée
-- ici).

create sequence deliberation_seq start with 1 increment by 50;

create table deliberation (
  id                        bigint       not null,
  verrou                    integer      not null,
  cree_le                   timestamp(6) not null,
  modifie_le                timestamp(6) not null,
  ecole_id                  bigint       not null,
  annee_academique_id       bigint       not null,
  niveau_id                 bigint       not null,
  statut                    varchar(20)  not null,
  parametre_deliberation_id bigint,
  date_pre_deliberation     timestamp(6),
  date_seance               timestamp(6),
  date_cloture              timestamp(6),
  date_publication          date,
  constraint pk_deliberation primary key (id),
  constraint fk_deliberation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_deliberation_id_ecole unique (id, ecole_id),
  constraint uk_deliberation_annee_niveau unique (ecole_id, annee_academique_id, niveau_id),
  constraint fk_deliberation_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint fk_deliberation_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_deliberation_parametres foreign key (parametre_deliberation_id, ecole_id)
    references parametre_deliberation (id, ecole_id),
  constraint ck_deliberation_statut check (statut in
    ('EN_PREPARATION', 'PRE_DELIBEREE', 'EN_SEANCE', 'CLOTUREE', 'ROUVERTE'))
);

create index ix_deliberation_niveau on deliberation (niveau_id);
create index ix_deliberation_parametres on deliberation (parametre_deliberation_id);

-- Règles figées : la délibération et la règle appartiennent à la même école (contrôlé par M7).
create table deliberation_regle (
  deliberation_id  bigint not null,
  regle_passage_id bigint not null,
  constraint pk_deliberation_regle primary key (deliberation_id, regle_passage_id),
  constraint fk_deliberation_regle_deliberation foreign key (deliberation_id)
    references deliberation (id),
  constraint fk_deliberation_regle_regle foreign key (regle_passage_id)
    references regle_passage (id)
);

create index ix_deliberation_regle_regle on deliberation_regle (regle_passage_id);

-- Décision 0017 : la situation académique est rattachée à sa délibération.
alter table situation_academique
  add constraint fk_situation_academique_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id);
