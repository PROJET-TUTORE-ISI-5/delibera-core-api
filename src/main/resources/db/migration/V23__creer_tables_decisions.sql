-- M7 – Délibération, lot 3 : décisions du jury et relèvements de notes (CU06).
--
-- Une décision par proposition (donc par version de situation) ; SOUS_CONDITION exige des UE
-- (decision_jury_ue). Un relèvement modifie le résultat d'EC d'une version, jamais une note ;
-- la situation est recalculée dans une nouvelle version (décision 0021).

alter table membre_jury
  add constraint uk_membre_jury_id_ecole unique (id, ecole_id);

create sequence decision_jury_seq start with 1 increment by 50;

create table decision_jury (
  id                      bigint        not null,
  verrou                  integer       not null,
  cree_le                 timestamp(6)  not null,
  modifie_le              timestamp(6)  not null,
  ecole_id                bigint        not null,
  proposition_decision_id bigint        not null,
  membre_jury_id          bigint        not null,
  etat                    varchar(30)   not null,
  motif                   varchar(1000) not null,
  date_decision           timestamp(6)  not null,
  constraint pk_decision_jury primary key (id),
  constraint fk_decision_jury_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_decision_jury_id_ecole unique (id, ecole_id),
  constraint uk_decision_jury_proposition unique (proposition_decision_id),
  constraint fk_decision_jury_proposition foreign key (proposition_decision_id, ecole_id)
    references proposition_decision (id, ecole_id),
  constraint fk_decision_jury_membre foreign key (membre_jury_id, ecole_id)
    references membre_jury (id, ecole_id),
  constraint ck_decision_jury_etat check (etat in ('ADMIS', 'AJOURNE', 'BLOQUE_POUR_DETTE',
    'ADMIS_APRES_RATTRAPAGE', 'SOUS_CONDITION'))
);

create index ix_decision_jury_membre on decision_jury (membre_jury_id);

create table decision_jury_ue (
  decision_jury_id bigint not null,
  maquette_ue_id   bigint not null,
  constraint pk_decision_jury_ue primary key (decision_jury_id, maquette_ue_id),
  constraint fk_decision_jury_ue_decision foreign key (decision_jury_id)
    references decision_jury (id),
  constraint fk_decision_jury_ue_maquette foreign key (maquette_ue_id)
    references maquette_ue (id)
);

create index ix_decision_jury_ue_maquette on decision_jury_ue (maquette_ue_id);

create sequence relevement_note_seq start with 1 increment by 50;

create table relevement_note (
  id                         bigint        not null,
  verrou                     integer       not null,
  cree_le                    timestamp(6)  not null,
  modifie_le                 timestamp(6)  not null,
  ecole_id                   bigint        not null,
  deliberation_id            bigint        not null,
  resultat_ec_id             bigint        not null,
  inscription_pedagogique_id bigint        not null,
  membre_jury_id             bigint        not null,
  ancienne_valeur            numeric(4, 2),
  nouvelle_valeur            numeric(4, 2) not null,
  motif                      varchar(1000) not null,
  date_relevement            timestamp(6)  not null,
  constraint pk_relevement_note primary key (id),
  constraint fk_relevement_note_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_relevement_note_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id),
  constraint fk_relevement_note_resultat_ec foreign key (resultat_ec_id, ecole_id)
    references resultat_ec (id, ecole_id),
  constraint fk_relevement_note_inscription foreign key (inscription_pedagogique_id, ecole_id)
    references inscription_pedagogique (id, ecole_id),
  constraint fk_relevement_note_membre foreign key (membre_jury_id, ecole_id)
    references membre_jury (id, ecole_id),
  constraint ck_relevement_note_valeurs check (nouvelle_valeur between 0 and 20
    and (ancienne_valeur is null or nouvelle_valeur > ancienne_valeur))
);

create index ix_relevement_note_deliberation on relevement_note (deliberation_id);
create index ix_relevement_note_inscription on relevement_note (inscription_pedagogique_id);
create index ix_relevement_note_membre on relevement_note (membre_jury_id);
create index ix_relevement_note_resultat_ec on relevement_note (resultat_ec_id);
