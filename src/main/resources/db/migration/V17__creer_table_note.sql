-- M5 – Import, lot 4 : notes de la session normale et du rattrapage.
--
-- Une note n'est jamais modifiée ni supprimée (BNF04) : une correction crée une nouvelle note,
-- l'ancienne devient inactive et la nouvelle la désigne (note_remplacee_id). Une seule note
-- active par inscription pédagogique et par évaluation.

create sequence note_seq start with 1 increment by 50;

create table note (
  id                          bigint        not null,
  verrou                      integer       not null,
  cree_le                     timestamp(6)  not null,
  modifie_le                  timestamp(6)  not null,
  ecole_id                    bigint        not null,
  inscription_pedagogique_id  bigint        not null,
  evaluation_id               bigint        not null,
  valeur                      numeric(4, 2),
  statut                      varchar(20)   not null,
  date_saisie                 timestamp(6)  not null,
  origine                     varchar(10)   not null,
  active                      boolean       not null,
  note_remplacee_id           bigint,
  import_fichier_id           bigint,
  constraint pk_note primary key (id),
  constraint fk_note_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_note_id_ecole unique (id, ecole_id),
  constraint fk_note_inscription foreign key (inscription_pedagogique_id, ecole_id)
    references inscription_pedagogique (id, ecole_id),
  constraint fk_note_evaluation foreign key (evaluation_id, ecole_id)
    references evaluation (id, ecole_id),
  constraint fk_note_remplacee foreign key (note_remplacee_id, ecole_id)
    references note (id, ecole_id),
  constraint fk_note_import foreign key (import_fichier_id, ecole_id)
    references import_fichier (id, ecole_id),
  -- Une note remplace au plus une note, et une note n'est remplacée qu'une fois.
  constraint uk_note_remplacee unique (note_remplacee_id),
  constraint ck_note_valeur check (valeur between 0 and 20),
  -- Valeur présente si et seulement si l'étudiant était présent ([Proposition] du SPEC).
  constraint ck_note_valeur_statut check ((statut = 'PRESENT') = (valeur is not null)),
  constraint ck_note_statut
    check (statut in ('PRESENT', 'ABSENT', 'ABSENT_JUSTIFIE', 'FRAUDE', 'DISPENSE')),
  constraint ck_note_origine check (origine in ('IMPORT', 'SAISIE'))
);

-- Une seule note active par inscription et par évaluation (OCL isUnique(evaluation)).
create unique index uk_note_active on note (inscription_pedagogique_id, evaluation_id)
  where active;
create index ix_note_evaluation on note (evaluation_id);
create index ix_note_import on note (import_fichier_id);
