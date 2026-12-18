-- M5 – Import, lot 5 : acquis des années antérieures et équivalences (type ACQUIS).
--
-- Un acquis crédite un EC à un étudiant, au titre d'une année. Il vient d'un import
-- (IMPORT_HISTORIQUE, EQUIVALENCE) ou, avec M7, de la clôture d'une délibération (DELIBERATION).
-- Un EC n'est crédité qu'une fois par étudiant (T10).

create sequence acquis_ec_seq start with 1 increment by 50;

create table acquis_ec (
  id                    bigint       not null,
  verrou                integer      not null,
  cree_le               timestamp(6) not null,
  modifie_le            timestamp(6) not null,
  ecole_id              bigint       not null,
  etudiant_id           bigint       not null,
  ec_id                 bigint       not null,
  annee_academique_id   bigint       not null,
  credits               integer      not null,
  origine               varchar(20)  not null,
  date_acquisition      date         not null,
  import_fichier_id     bigint,
  constraint pk_acquis_ec primary key (id),
  constraint fk_acquis_ec_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_acquis_ec_id_ecole unique (id, ecole_id),
  -- Un EC n'est crédité qu'une fois par étudiant (T10).
  constraint uk_acquis_ec unique (etudiant_id, ec_id),
  constraint fk_acquis_ec_etudiant foreign key (etudiant_id, ecole_id)
    references etudiant (id, ecole_id),
  constraint fk_acquis_ec_ec foreign key (ec_id, ecole_id) references ec (id, ecole_id),
  constraint fk_acquis_ec_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint fk_acquis_ec_import foreign key (import_fichier_id, ecole_id)
    references import_fichier (id, ecole_id),
  constraint ck_acquis_ec_credits check (credits > 0),
  constraint ck_acquis_ec_origine
    check (origine in ('DELIBERATION', 'IMPORT_HISTORIQUE', 'EQUIVALENCE'))
);

create index ix_acquis_ec_ec on acquis_ec (ec_id);
create index ix_acquis_ec_import on acquis_ec (import_fichier_id);
