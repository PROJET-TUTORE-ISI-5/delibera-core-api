-- M10 – Notifications : file d'envoi des courriels (décision 0005).
-- Écrite dans la transaction de l'appelant ; une tâche planifiée envoie les lignes dues.

create sequence courriel_seq start with 1 increment by 50;

create table courriel (
  id                  bigint       not null,
  verrou              integer      not null,
  cree_le             timestamp(6) not null,
  modifie_le          timestamp(6) not null,
  type                varchar(30)  not null,
  destinataire        varchar(254) not null,
  -- Variables du modèle en JSON chiffré (AES-256-GCM) ; effacées après l'envoi ou l'abandon.
  variables_chiffrees text,
  statut              varchar(20)  not null,
  nb_tentatives       integer      not null,
  prochaine_tentative timestamp(6),
  envoye_le           timestamp(6),
  derniere_erreur     varchar(255),
  -- Nul pour les courriels de la plateforme (amorçage de son administrateur).
  ecole_id            bigint,
  constraint pk_courriel primary key (id),
  constraint fk_courriel_ecole foreign key (ecole_id) references ecole (id),
  constraint ck_courriel_statut check (statut in ('EN_ATTENTE', 'ENVOYE', 'ABANDONNE')),
  constraint ck_courriel_variables check (statut = 'EN_ATTENTE' or variables_chiffrees is null)
);

-- Tâche d'envoi : courriels en attente dont la prochaine tentative est due.
create index ix_courriel_a_envoyer on courriel (prochaine_tentative) where statut = 'EN_ATTENTE';
