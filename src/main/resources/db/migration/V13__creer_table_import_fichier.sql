-- M5 – Import (CU03, CU07) : fichiers téléversés et leur provenance.
--
-- Un import est EN_ATTENTE entre l'aperçu et la validation : son contenu est gardé en base
-- (décision 0009), isolé par école, et supprimé au bout de 24 heures s'il n'est pas validé.
-- À la validation, le contenu est effacé : seules les métadonnées restent (nom, empreinte,
-- nombres de lignes), pour la provenance des données importées.

create sequence import_fichier_seq start with 1 increment by 50;

create table import_fichier (
  id                  bigint       not null,
  verrou              integer      not null,
  cree_le             timestamp(6) not null,
  modifie_le          timestamp(6) not null,
  ecole_id            bigint       not null,
  annee_academique_id bigint       not null,
  type_donnees        varchar(30)  not null,
  statut              varchar(20)  not null,
  nom_fichier         varchar(255) not null,
  empreinte_sha256    varchar(64)  not null,
  contenu             bytea,
  date_import         timestamp(6) not null,
  date_validation     timestamp(6),
  nb_lignes           integer      not null,
  nb_anomalies        integer      not null,
  nb_importees        integer      not null,
  nb_exclues          integer      not null,
  constraint pk_import_fichier primary key (id),
  constraint fk_import_fichier_ecole foreign key (ecole_id) references ecole (id),
  constraint uk_import_fichier_id_ecole unique (id, ecole_id),
  constraint fk_import_fichier_annee foreign key (annee_academique_id, ecole_id)
    references annee_academique (id, ecole_id),
  constraint ck_import_fichier_type check (type_donnees in ('ETUDIANTS_INSCRIPTIONS', 'MAQUETTE',
    'INSCRIPTIONS_PEDAGOGIQUES', 'NOTES', 'NOTES_RATTRAPAGE', 'ACQUIS')),
  constraint ck_import_fichier_statut check (statut in ('EN_ATTENTE', 'VALIDE')),
  -- Le contenu n'existe que tant que l'import attend sa validation.
  constraint ck_import_fichier_contenu check ((statut = 'EN_ATTENTE') = (contenu is not null)),
  constraint ck_import_fichier_validation
    check ((statut = 'VALIDE') = (date_validation is not null)),
  constraint ck_import_fichier_nombres check (nb_lignes >= 0 and nb_anomalies >= 0
    and nb_importees >= 0 and nb_exclues >= 0)
);

create index ix_import_fichier_ecole on import_fichier (ecole_id);
create index ix_import_fichier_annee on import_fichier (annee_academique_id);
-- Second import du même fichier (CU03) : recherche par empreinte.
create index ix_import_fichier_empreinte on import_fichier (ecole_id, empreinte_sha256);
-- Purge des imports en attente (décision 0009).
create index ix_import_fichier_attente on import_fichier (date_import) where statut = 'EN_ATTENTE';
