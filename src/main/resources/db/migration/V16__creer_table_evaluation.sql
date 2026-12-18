-- M3 – Évaluations (décision 0010) : une épreuve d'un type d'évaluation dans une session de
-- l'année, souvent créée par l'import des notes (M5, lot 4). Unicité du libellé par type
-- d'évaluation et par session ; date facultative.

create sequence evaluation_seq start with 1 increment by 50;

create table evaluation (
  id                    bigint       not null,
  verrou                integer      not null,
  cree_le               timestamp(6) not null,
  modifie_le            timestamp(6) not null,
  ecole_id              bigint       not null,
  type_evaluation_id    bigint       not null,
  session_evaluation_id bigint       not null,
  libelle               varchar(100) not null,
  date_evaluation       date,
  constraint pk_evaluation primary key (id),
  constraint fk_evaluation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_evaluation_id_ecole unique (id, ecole_id),
  constraint fk_evaluation_type foreign key (type_evaluation_id, ecole_id)
    references type_evaluation (id, ecole_id),
  constraint fk_evaluation_session foreign key (session_evaluation_id, ecole_id)
    references session_evaluation (id, ecole_id),
  constraint uk_evaluation_libelle unique (type_evaluation_id, session_evaluation_id, libelle)
);

create index ix_evaluation_session on evaluation (session_evaluation_id);
