-- M7 – Délibération, lot 5 : réclamations et réouverture (CU14, décision 0023).
--
-- Une réclamation est saisie par le gestionnaire ; hors délai, elle est close HORS_DELAI. La
-- réouverture, demandée par le gestionnaire sur une réclamation et autorisée par le président,
-- est enregistrée sur cette réclamation. Les acquis accordés par une délibération y sont liés :
-- une nouvelle clôture les aligne sur les situations en vigueur.

alter table deliberation
  add column date_reouverture timestamp(6);

alter table acquis_ec
  add column deliberation_id bigint,
  add constraint fk_acquis_ec_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id),
  add constraint ck_acquis_ec_deliberation
    check (deliberation_id is null or origine = 'DELIBERATION');

create index ix_acquis_ec_deliberation on acquis_ec (deliberation_id);

create sequence reclamation_seq start with 1 increment by 50;

create table reclamation (
  id                      bigint        not null,
  verrou                  integer       not null,
  cree_le                 timestamp(6)  not null,
  modifie_le              timestamp(6)  not null,
  ecole_id                bigint        not null,
  numero                  varchar(40)   not null,
  deliberation_id         bigint        not null,
  inscription_annuelle_id bigint        not null,
  resultat_ec_id          bigint,
  objet                   varchar(200)  not null,
  motif                   varchar(2000) not null,
  date_depot              date          not null,
  statut                  varchar(20)   not null,
  issue                   varchar(2000),
  date_cloture            timestamp(6),
  enregistree_par         bigint        not null,
  motif_demande           varchar(1000),
  date_demande            timestamp(6),
  demandee_par            bigint,
  motif_reouverture       varchar(1000),
  date_reouverture        timestamp(6),
  autorisee_par           bigint,
  constraint pk_reclamation primary key (id),
  constraint fk_reclamation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_reclamation_numero unique (ecole_id, numero),
  constraint fk_reclamation_deliberation foreign key (deliberation_id, ecole_id)
    references deliberation (id, ecole_id),
  constraint fk_reclamation_inscription foreign key (inscription_annuelle_id, ecole_id)
    references inscription_annuelle (id, ecole_id),
  constraint fk_reclamation_resultat_ec foreign key (resultat_ec_id, ecole_id)
    references resultat_ec (id, ecole_id),
  constraint fk_reclamation_enregistree_par foreign key (enregistree_par)
    references utilisateur (id),
  constraint fk_reclamation_demandee_par foreign key (demandee_par) references utilisateur (id),
  constraint fk_reclamation_autorisee_par foreign key (autorisee_par)
    references utilisateur (id),
  constraint ck_reclamation_statut check (statut in ('RECUE', 'EN_INSTRUCTION', 'ACCEPTEE',
    'REJETEE', 'HORS_DELAI')),
  constraint ck_reclamation_cloture check ((statut in ('ACCEPTEE', 'REJETEE', 'HORS_DELAI'))
    = (date_cloture is not null and issue is not null)),
  constraint ck_reclamation_reouverture check (date_reouverture is null
    or date_demande is not null)
);

create index ix_reclamation_deliberation on reclamation (deliberation_id);
create index ix_reclamation_inscription on reclamation (inscription_annuelle_id);
create index ix_reclamation_resultat_ec on reclamation (resultat_ec_id);
