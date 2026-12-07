-- M3 – Référentiel : cycles et niveaux (décision 0002, première partie de CU01).
-- Les codes sont uniques au sein de l'école ; les index uniques (ecole_id, code) servent aussi
-- d'index sur ecole_id.

create sequence cycle_seq start with 1 increment by 50;

create table cycle (
  id         bigint       not null,
  verrou     integer      not null,
  cree_le    timestamp(6) not null,
  modifie_le timestamp(6) not null,
  ecole_id   bigint       not null,
  code       varchar(20)  not null,
  libelle    varchar(150) not null,
  constraint pk_cycle primary key (id),
  constraint fk_cycle_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_cycle_ecole_code unique (ecole_id, code),
  -- Cible des clés étrangères composées : un objet relié appartient à la même école (OCL memeEcole).
  constraint uk_cycle_id_ecole unique (id, ecole_id)
);

create sequence niveau_seq start with 1 increment by 50;

create table niveau (
  id                bigint       not null,
  verrou            integer      not null,
  cree_le           timestamp(6) not null,
  modifie_le        timestamp(6) not null,
  ecole_id          bigint       not null,
  code              varchar(20)  not null,
  numero            integer      not null,
  libelle           varchar(150) not null,
  -- Indépendant du niveau suivant : L3 est diplômant et a un suivant (M1).
  diplomant         boolean      not null,
  cycle_id          bigint       not null,
  -- Relation « précéder » (0..1 / 0..1) ; le suivant peut être dans un autre cycle (L3 -> M1).
  niveau_suivant_id bigint,
  constraint pk_niveau primary key (id),
  constraint fk_niveau_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_niveau_ecole_code unique (ecole_id, code),
  constraint uk_niveau_id_ecole unique (id, ecole_id),
  constraint fk_niveau_cycle foreign key (cycle_id, ecole_id) references cycle (id, ecole_id),
  constraint fk_niveau_suivant foreign key (niveau_suivant_id, ecole_id)
    references niveau (id, ecole_id),
  -- Un niveau a au plus un niveau précédent.
  constraint uk_niveau_suivant unique (niveau_suivant_id),
  constraint ck_niveau_pas_son_propre_suivant check (niveau_suivant_id <> id)
);

create index ix_niveau_cycle on niveau (cycle_id);
