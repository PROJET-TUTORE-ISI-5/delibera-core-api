-- M5 – Import, lot 2 : étudiants et inscriptions annuelles (CU03, type ETUDIANTS_INSCRIPTIONS).
--
-- Un étudiant est identifié par son matricule, unique dans l'école. Il a au plus une inscription
-- annuelle par année (SPEC M5, section 6) : elle le place dans un niveau et une filière, et
-- éventuellement une spécialité et une classe. Les clés étrangères sont composées
-- (id, ecole_id), comme dans le référentiel : une inscription ne peut viser aucun objet d'une
-- autre école. import_fichier_id garde la provenance (nul pour une donnée saisie à la main).

create sequence etudiant_seq start with 1 increment by 50;

create table etudiant (
  id                bigint       not null,
  verrou            integer      not null,
  cree_le           timestamp(6) not null,
  modifie_le        timestamp(6) not null,
  ecole_id          bigint       not null,
  matricule         varchar(30)  not null,
  nom               varchar(100) not null,
  prenom            varchar(100) not null,
  import_fichier_id bigint,
  constraint pk_etudiant primary key (id),
  constraint fk_etudiant_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_etudiant_id_ecole unique (id, ecole_id),
  constraint uk_etudiant_ecole_matricule unique (ecole_id, matricule),
  constraint fk_etudiant_import foreign key (import_fichier_id, ecole_id)
    references import_fichier (id, ecole_id)
);

create index ix_etudiant_import on etudiant (import_fichier_id);

create sequence inscription_annuelle_seq start with 1 increment by 50;

create table inscription_annuelle (
  id                  bigint       not null,
  verrou              integer      not null,
  cree_le             timestamp(6) not null,
  modifie_le          timestamp(6) not null,
  ecole_id            bigint       not null,
  etudiant_id         bigint       not null,
  annee_academique_id bigint       not null,
  niveau_id           bigint       not null,
  filiere_id          bigint       not null,
  specialite_id       bigint,
  classe_id           bigint,
  statut              varchar(20)  not null,
  date_inscription    date,
  import_fichier_id   bigint,
  constraint pk_inscription_annuelle primary key (id),
  constraint fk_inscription_annuelle_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_inscription_annuelle_id_ecole unique (id, ecole_id),
  -- Une seule inscription annuelle par étudiant et par année.
  constraint uk_inscription_annuelle_etudiant_annee unique (etudiant_id, annee_academique_id),
  constraint fk_inscription_annuelle_etudiant foreign key (etudiant_id, ecole_id)
    references etudiant (id, ecole_id),
  constraint fk_inscription_annuelle_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint fk_inscription_annuelle_niveau foreign key (niveau_id, ecole_id)
    references niveau (id, ecole_id),
  constraint fk_inscription_annuelle_filiere foreign key (filiere_id, ecole_id)
    references filiere (id, ecole_id),
  constraint fk_inscription_annuelle_specialite foreign key (specialite_id, ecole_id)
    references specialite (id, ecole_id),
  constraint fk_inscription_annuelle_classe foreign key (classe_id, ecole_id)
    references classe (id, ecole_id),
  constraint fk_inscription_annuelle_import foreign key (import_fichier_id, ecole_id)
    references import_fichier (id, ecole_id),
  constraint ck_inscription_annuelle_statut
    check (statut in ('NOUVEAU', 'PASSANT', 'REDOUBLANT'))
);

create index ix_inscription_annuelle_annee_niveau
  on inscription_annuelle (annee_academique_id, niveau_id);
create index ix_inscription_annuelle_import on inscription_annuelle (import_fichier_id);
