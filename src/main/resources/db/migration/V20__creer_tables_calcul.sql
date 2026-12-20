-- M6 – Calcul, lot 4 : enregistrement des résultats (décisions 0014 et 0017).
--
-- Une situation académique est calculée pour une inscription annuelle et une délibération (M7).
-- Chaque recalcul crée une nouvelle version ; une seule est en vigueur par inscription et par
-- délibération, les précédentes restent consultables. deliberation_id restera sans clé étrangère
-- tant que M7 n'existe pas : la migration de M7 l'ajoutera.
-- Une situation détaille ses résultats d'UE et d'EC, constate ses dettes et aboutit à une
-- proposition de décision, avec ses options de relèvement et ses UE prioritaires.

create sequence situation_academique_seq start with 1 increment by 50;
create sequence resultat_ue_seq start with 1 increment by 50;
create sequence resultat_ec_seq start with 1 increment by 50;
create sequence dette_seq start with 1 increment by 50;
create sequence proposition_decision_seq start with 1 increment by 50;
create sequence option_relevement_seq start with 1 increment by 50;
create sequence ue_prioritaire_seq start with 1 increment by 50;

create table situation_academique (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  deliberation_id         bigint       not null,
  inscription_annuelle_id bigint       not null,
  version                 integer      not null,
  en_vigueur              boolean      not null,
  version_precedente_id   bigint,
  credits_annuels         integer      not null,
  credits_cumules         integer      not null,
  dette_totale            integer      not null,
  moyenne                 numeric(4, 2),
  date_calcul             timestamp(6),
  constraint pk_situation_academique primary key (id),
  constraint fk_situation_academique_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_situation_academique_id_ecole unique (id, ecole_id),
  constraint uk_situation_academique_version
    unique (deliberation_id, inscription_annuelle_id, version),
  constraint fk_situation_academique_inscription foreign key (inscription_annuelle_id, ecole_id)
    references inscription_annuelle (id, ecole_id),
  constraint fk_situation_academique_precedente foreign key (version_precedente_id, ecole_id)
    references situation_academique (id, ecole_id),
  constraint ck_situation_academique_version check (version > 0),
  constraint ck_situation_academique_credits
    check (credits_annuels >= 0 and credits_cumules >= 0 and dette_totale >= 0),
  constraint ck_situation_academique_moyenne check (moyenne between 0 and 20)
);

-- Une seule situation en vigueur par inscription et par délibération.
create unique index uk_situation_academique_en_vigueur
  on situation_academique (deliberation_id, inscription_annuelle_id) where en_vigueur;
create index ix_situation_academique_inscription on situation_academique (inscription_annuelle_id);

create table resultat_ue (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  situation_academique_id bigint       not null,
  maquette_ue_id          bigint       not null,
  complete                boolean      not null,
  moyenne                 numeric(4, 2),
  valide                  boolean      not null,
  credits_acquis          integer      not null,
  constraint pk_resultat_ue primary key (id),
  constraint fk_resultat_ue_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_resultat_ue_id_ecole unique (id, ecole_id),
  constraint fk_resultat_ue_situation foreign key (situation_academique_id, ecole_id)
    references situation_academique (id, ecole_id),
  constraint fk_resultat_ue_maquette foreign key (maquette_ue_id, ecole_id)
    references maquette_ue (id, ecole_id),
  constraint ck_resultat_ue_credits check (credits_acquis >= 0),
  constraint ck_resultat_ue_moyenne check (moyenne between 0 and 20)
);

create index ix_resultat_ue_situation on resultat_ue (situation_academique_id);
create index ix_resultat_ue_maquette on resultat_ue (maquette_ue_id);

create table resultat_ec (
  id                         bigint       not null,
  verrou                     integer      not null,
  cree_le                    timestamp(6) not null,
  modifie_le                 timestamp(6) not null,
  ecole_id                   bigint       not null,
  resultat_ue_id             bigint       not null,
  inscription_pedagogique_id bigint       not null,
  note_ec                    numeric(4, 2),
  note_relevee               numeric(4, 2),
  valide                     boolean      not null,
  eliminatoire               boolean      not null,
  credits_acquis             integer      not null,
  constraint pk_resultat_ec primary key (id),
  constraint fk_resultat_ec_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_resultat_ec_id_ecole unique (id, ecole_id),
  constraint fk_resultat_ec_resultat_ue foreign key (resultat_ue_id, ecole_id)
    references resultat_ue (id, ecole_id),
  constraint fk_resultat_ec_inscription foreign key (inscription_pedagogique_id, ecole_id)
    references inscription_pedagogique (id, ecole_id),
  constraint ck_resultat_ec_notes
    check (note_ec between 0 and 20 and note_relevee between 0 and 20),
  constraint ck_resultat_ec_credits check (credits_acquis >= 0)
);

create index ix_resultat_ec_resultat_ue on resultat_ec (resultat_ue_id);
create index ix_resultat_ec_inscription on resultat_ec (inscription_pedagogique_id);

create table dette (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  situation_academique_id bigint       not null,
  ec_id                   bigint       not null,
  credits                 integer      not null,
  niveau_origine_id       bigint       not null,
  annee_origine_id        bigint       not null,
  constraint pk_dette primary key (id),
  constraint fk_dette_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_dette_id_ecole unique (id, ecole_id),
  constraint fk_dette_situation foreign key (situation_academique_id, ecole_id)
    references situation_academique (id, ecole_id),
  constraint fk_dette_ec foreign key (ec_id, ecole_id) references ec (id, ecole_id),
  constraint fk_dette_niveau foreign key (niveau_origine_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_dette_annee foreign key (annee_origine_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint ck_dette_credits check (credits > 0)
);

create index ix_dette_situation on dette (situation_academique_id);
create index ix_dette_ec on dette (ec_id);

-- Décision 0010 : l'inscription pédagogique de motif DETTE désigne la dette qu'elle reprend.
-- Aucune dette n'existe encore : le rattachement à l'import viendra avec M7 (décision 0017).
alter table inscription_pedagogique
  add constraint fk_inscription_pedagogique_dette foreign key (dette_id, ecole_id)
    references dette (id, ecole_id);
create index ix_inscription_pedagogique_dette on inscription_pedagogique (dette_id);

create table proposition_decision (
  id                      bigint        not null,
  verrou                  integer       not null,
  cree_le                 timestamp(6)  not null,
  modifie_le              timestamp(6)  not null,
  ecole_id                bigint        not null,
  situation_academique_id bigint        not null,
  etat_propose            varchar(30)   not null,
  explication             varchar(2000) not null,
  regle_passage_id        bigint        not null,
  condition_derogee_id    bigint,
  constraint pk_proposition_decision primary key (id),
  constraint fk_proposition_decision_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_proposition_decision_id_ecole unique (id, ecole_id),
  constraint uk_proposition_decision_situation unique (situation_academique_id),
  constraint fk_proposition_decision_situation foreign key (situation_academique_id, ecole_id)
    references situation_academique (id, ecole_id),
  constraint fk_proposition_decision_regle foreign key (regle_passage_id, ecole_id)
    references regle_passage (id, ecole_id),
  constraint fk_proposition_decision_condition foreign key (condition_derogee_id)
    references condition_regle (id),
  -- SOUS_CONDITION n'est jamais proposé : seul le jury le décide (M7).
  constraint ck_proposition_decision_etat check (etat_propose in
    ('ADMIS', 'A_DELIBERER', 'AJOURNE', 'BLOQUE_POUR_DETTE', 'ADMIS_APRES_RATTRAPAGE'))
);

create index ix_proposition_decision_regle on proposition_decision (regle_passage_id);
create index ix_proposition_decision_condition on proposition_decision (condition_derogee_id);

create table option_relevement (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  proposition_decision_id bigint       not null,
  resultat_ec_id          bigint       not null,
  note_actuelle           numeric(4, 2) not null,
  note_cible              numeric(4, 2) not null,
  points_ajoutes          numeric(4, 2) not null,
  credits_obtenus         integer      not null,
  rang                    integer      not null,
  constraint pk_option_relevement primary key (id),
  constraint fk_option_relevement_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_option_relevement_proposition foreign key (proposition_decision_id, ecole_id)
    references proposition_decision (id, ecole_id),
  constraint fk_option_relevement_resultat_ec foreign key (resultat_ec_id, ecole_id)
    references resultat_ec (id, ecole_id),
  constraint uk_option_relevement_rang unique (proposition_decision_id, rang),
  constraint ck_option_relevement_rang check (rang > 0),
  constraint ck_option_relevement_points check (points_ajoutes > 0)
);

create index ix_option_relevement_resultat_ec on option_relevement (resultat_ec_id);

create table ue_prioritaire (
  id                      bigint       not null,
  verrou                  integer      not null,
  cree_le                 timestamp(6) not null,
  modifie_le              timestamp(6) not null,
  ecole_id                bigint       not null,
  proposition_decision_id bigint       not null,
  resultat_ue_id          bigint       not null,
  credits_apportes        integer      not null,
  ecart                   numeric(4, 2) not null,
  rang                    integer      not null,
  constraint pk_ue_prioritaire primary key (id),
  constraint fk_ue_prioritaire_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_ue_prioritaire_proposition foreign key (proposition_decision_id, ecole_id)
    references proposition_decision (id, ecole_id),
  constraint fk_ue_prioritaire_resultat_ue foreign key (resultat_ue_id, ecole_id)
    references resultat_ue (id, ecole_id),
  constraint uk_ue_prioritaire_rang unique (proposition_decision_id, rang),
  constraint ck_ue_prioritaire_rang check (rang > 0),
  constraint ck_ue_prioritaire_credits check (credits_apportes > 0),
  constraint ck_ue_prioritaire_ecart check (ecart >= 0)
);

create index ix_ue_prioritaire_resultat_ue on ue_prioritaire (resultat_ue_id);
