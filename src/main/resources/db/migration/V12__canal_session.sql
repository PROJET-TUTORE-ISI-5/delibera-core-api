-- M1 – Décision 0008 : canal de la session (site web ou application mobile), posé à l'ouverture et
-- jamais modifié. Les sessions déjà ouvertes l'ont été par le site web.
alter table session_utilisateur
  add column canal varchar(10) not null default 'WEB'
    constraint ck_session_utilisateur_canal check (canal in ('WEB', 'MOBILE'));

alter table session_utilisateur alter column canal drop default;
