-- M4 – Règles et paramètres (CU02, CU13). Même modèle que V7 et V8 : codes uniques dans l'école,
-- clés étrangères composées (id, ecole_id) pour qu'un objet relié appartienne à la même école.
--
-- Une version porte un statut BROUILLON, ACTIVE ou ARCHIVEE (décision 0007, à la place du booléen
-- « active » du cahier). Les index uniques partiels portent les invariants du SPEC (section 7) :
-- une seule version active par portée, un seul brouillon par règle ou par jeu.

create sequence regle_passage_seq start with 1 increment by 50;

create table regle_passage (
  id              bigint       not null,
  verrou          integer      not null,
  cree_le         timestamp(6) not null,
  modifie_le      timestamp(6) not null,
  ecole_id        bigint       not null,
  code            varchar(30)  not null,
  libelle         varchar(150) not null,
  version         integer      not null,
  statut          varchar(20)  not null,
  date_effet      date         not null,
  date_activation timestamp(6),
  combinaison     varchar(5)   not null,
  niveau_id       bigint       not null,
  filiere_id      bigint,
  specialite_id   bigint,
  constraint pk_regle_passage primary key (id),
  constraint fk_regle_passage_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_regle_passage_id_ecole unique (id, ecole_id),
  constraint uk_regle_passage_code_version unique (ecole_id, code, version),
  constraint fk_regle_passage_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_regle_passage_filiere foreign key (filiere_id, ecole_id)
    references filiere (id, ecole_id),
  constraint fk_regle_passage_specialite foreign key (specialite_id, ecole_id)
    references specialite (id, ecole_id),
  constraint ck_regle_passage_version check (version > 0),
  constraint ck_regle_passage_statut check (statut in ('BROUILLON', 'ACTIVE', 'ARCHIVEE')),
  constraint ck_regle_passage_combinaison check (combinaison in ('ET', 'OU')),
  -- Une spécialité de portée appartient à la filière de portée (contrôlé par le service).
  constraint ck_regle_passage_specialite check (specialite_id is null or filiere_id is not null),
  constraint ck_regle_passage_activation
    check ((statut = 'BROUILLON') = (date_activation is null))
);

create index ix_regle_passage_ecole on regle_passage (ecole_id);
create index ix_regle_passage_niveau on regle_passage (niveau_id);

-- OCL porteeUnique : une seule règle active par (niveau, filière, spécialité) dans l'école.
create unique index uk_regle_passage_active_portee on regle_passage
  (ecole_id, niveau_id, coalesce(filiere_id, 0), coalesce(specialite_id, 0))
  where statut = 'ACTIVE';

-- Un seul brouillon par règle : il se reprend plutôt que de se dédoubler.
create unique index uk_regle_passage_brouillon on regle_passage (ecole_id, code)
  where statut = 'BROUILLON';

create sequence condition_regle_seq start with 1 increment by 50;

create table condition_regle (
  id               bigint       not null,
  verrou           integer      not null,
  cree_le          timestamp(6) not null,
  modifie_le       timestamp(6) not null,
  ecole_id         bigint       not null,
  regle_passage_id bigint       not null,
  ordre            integer      not null,
  variable         varchar(30)  not null,
  operateur        varchar(20)  not null,
  valeur           numeric(8,2) not null,
  derogeable       boolean      not null,
  seuil_limite     numeric(8,2),
  niveau_id        bigint,
  ue_id            bigint,
  constraint pk_condition_regle primary key (id),
  constraint fk_condition_regle_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_condition_regle_regle foreign key (regle_passage_id, ecole_id)
    references regle_passage (id, ecole_id),
  constraint fk_condition_regle_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_condition_regle_ue foreign key (ue_id, ecole_id) references ue (id, ecole_id),
  constraint uk_condition_regle_ordre unique (regle_passage_id, ordre),
  constraint ck_condition_regle_ordre check (ordre > 0),
  constraint ck_condition_regle_variable check (variable in
    ('CREDITS_ANNUELS', 'CREDITS_CUMULES', 'DETTE_NIVEAU', 'UE_VALIDEE', 'MOYENNE_ANNUELLE')),
  constraint ck_condition_regle_operateur check (operateur in
    ('SUP_EGAL', 'SUP', 'INF_EGAL', 'INF', 'EGAL', 'DIFFERENT')),
  -- OCL ConditionRegle : un seuil limite seulement sur une condition dérogeable.
  constraint ck_condition_regle_seuil check (seuil_limite is null or derogeable),
  -- DETTE_NIVEAU vise un niveau, UE_VALIDEE une UE ; les autres variables, ni l'un ni l'autre.
  constraint ck_condition_regle_niveau check ((variable = 'DETTE_NIVEAU') = (niveau_id is not null)),
  constraint ck_condition_regle_ue check ((variable = 'UE_VALIDEE') = (ue_id is not null))
);

create index ix_condition_regle_regle on condition_regle (regle_passage_id);

create sequence parametre_deliberation_seq start with 1 increment by 50;

create table parametre_deliberation (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  annee_academique_id     bigint       not null,
  cycle_id                bigint,
  niveau_id               bigint,
  version                 integer      not null,
  statut                  varchar(20)  not null,
  date_activation         timestamp(6),
  credits_annee           integer      not null,
  note_validation         numeric(5,2) not null,
  note_eliminatoire       numeric(5,2) not null,
  capitalisation_ec       boolean      not null,
  mode_rattrapage         varchar(20)  not null,
  mode_moyenne            varchar(30)  not null,
  combinaison_cc          varchar(20)  not null,
  traitement_absence      varchar(20)  not null,
  delai_reclamation_jours integer      not null,
  historique_annees       integer      not null,
  constraint pk_parametre_deliberation primary key (id),
  constraint fk_parametre_deliberation_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_parametre_deliberation_id_ecole unique (id, ecole_id),
  constraint fk_parametre_deliberation_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint fk_parametre_deliberation_cycle foreign key (cycle_id, ecole_id)
    references cycle (id, ecole_id),
  constraint fk_parametre_deliberation_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  -- Portée : toute l'école (ni cycle ni niveau), un cycle ou un niveau.
  constraint ck_parametre_deliberation_portee check (cycle_id is null or niveau_id is null),
  constraint ck_parametre_deliberation_version check (version > 0),
  constraint ck_parametre_deliberation_statut
    check (statut in ('BROUILLON', 'ACTIVE', 'ARCHIVEE')),
  constraint ck_parametre_deliberation_activation
    check ((statut = 'BROUILLON') = (date_activation is null)),
  constraint ck_parametre_deliberation_credits check (credits_annee > 0),
  constraint ck_parametre_deliberation_notes check (
    note_validation between 0 and 20 and note_eliminatoire between 0 and 20
    and note_eliminatoire < note_validation),
  constraint ck_parametre_deliberation_delais
    check (delai_reclamation_jours >= 0 and historique_annees >= 0),
  constraint ck_parametre_deliberation_rattrapage
    check (mode_rattrapage in ('REMPLACE_SN', 'MEILLEURE_NOTE')),
  constraint ck_parametre_deliberation_moyenne
    check (mode_moyenne in ('PONDEREE_PAR_CREDITS', 'ARITHMETIQUE')),
  constraint ck_parametre_deliberation_cc check (combinaison_cc in ('MOYENNE', 'MEILLEURE_NOTE')),
  constraint ck_parametre_deliberation_absence
    check (traitement_absence in ('ZERO', 'NON_EVALUE'))
);

create index ix_parametre_deliberation_annee on parametre_deliberation (annee_academique_id);

-- Versions d'un même jeu : même école, même année, même portée.
create unique index uk_parametre_deliberation_version on parametre_deliberation
  (ecole_id, annee_academique_id, coalesce(cycle_id, 0), coalesce(niveau_id, 0), version);

-- Un seul jeu actif par portée et par année (SPEC, section 7 ; décision du 08/12/2026).
create unique index uk_parametre_deliberation_actif on parametre_deliberation
  (ecole_id, annee_academique_id, coalesce(cycle_id, 0), coalesce(niveau_id, 0))
  where statut = 'ACTIVE';

create unique index uk_parametre_deliberation_brouillon on parametre_deliberation
  (ecole_id, annee_academique_id, coalesce(cycle_id, 0), coalesce(niveau_id, 0))
  where statut = 'BROUILLON';
