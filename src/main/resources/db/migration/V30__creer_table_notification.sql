-- M10 – Notifications dans l'application (cloche du web et du mobile, décision 0039).
-- Écrites dans la transaction de l'appelant ; supprimées 15 jours après leur création.

create sequence notification_seq start with 1 increment by 50;

create table notification (
  id              bigint        not null,
  verrou          integer       not null,
  cree_le         timestamp(6)  not null,
  modifie_le      timestamp(6)  not null,
  ecole_id        bigint        not null,
  destinataire_id bigint        not null,
  type            varchar(40)   not null,
  titre           varchar(200)  not null,
  message         varchar(500)  not null,
  -- Délibération concernée : les clients en tirent le lien à ouvrir.
  deliberation_id bigint,
  lue_le          timestamp(6),
  constraint pk_notification primary key (id),
  constraint fk_notification_ecole foreign key (ecole_id) references ecole (id),
  constraint fk_notification_destinataire foreign key (destinataire_id)
    references utilisateur (id) on delete cascade,
  constraint fk_notification_deliberation foreign key (deliberation_id)
    references deliberation (id) on delete cascade
);

-- Cloche : notifications d'un compte, les plus récentes d'abord, et nombre de non lues.
create index ix_notification_destinataire on notification (destinataire_id, cree_le desc);
create index ix_notification_non_lue on notification (destinataire_id) where lue_le is null;
-- Purge quotidienne des notifications de plus de 15 jours.
create index ix_notification_cree_le on notification (cree_le);
