-- M5 – Import, lot 3 : inscriptions aux enseignements (type INSCRIPTIONS_PEDAGOGIQUES).
--
-- Une inscription pédagogique relie l'inscription annuelle d'un étudiant à un enseignement de la
-- maquette de la même année, au plus une fois. Motif NORMAL (enseignement de son niveau) ou
-- DETTE (EC à repasser). dette_id restera sans clé étrangère tant que M6 n'existe pas
-- (décision 0010) : M6 ajoutera la contrainte et reliera les inscriptions déjà importées.

create sequence inscription_pedagogique_seq start with 1 increment by 50;

create table inscription_pedagogique (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  inscription_annuelle_id bigint       not null,
  enseignement_id         bigint       not null,
  motif                   varchar(10)  not null,
  dette_id                bigint,
  import_fichier_id       bigint,
  constraint pk_inscription_pedagogique primary key (id),
  constraint fk_inscription_pedagogique_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_inscription_pedagogique_id_ecole unique (id, ecole_id),
  -- Un étudiant ne suit un enseignement qu'une fois par année (OCL isUnique(enseignement)).
  constraint uk_inscription_pedagogique unique (inscription_annuelle_id, enseignement_id),
  constraint fk_inscription_pedagogique_inscription
    foreign key (inscription_annuelle_id, ecole_id)
    references inscription_annuelle (id, ecole_id),
  constraint fk_inscription_pedagogique_enseignement foreign key (enseignement_id, ecole_id)
    references enseignement (id, ecole_id),
  constraint fk_inscription_pedagogique_import foreign key (import_fichier_id, ecole_id)
    references import_fichier (id, ecole_id),
  constraint ck_inscription_pedagogique_motif check (motif in ('NORMAL', 'DETTE'))
);

create index ix_inscription_pedagogique_enseignement on inscription_pedagogique (enseignement_id);
create index ix_inscription_pedagogique_import on inscription_pedagogique (import_fichier_id);
