-- M1 – Code de connexion par e-mail (décision 0038) : un compte sans application
-- d'authentification reçoit un code à 6 chiffres. Le jeton de l'étape CODE_EMAIL porte
-- l'empreinte du code (jamais le code en clair) et l'heure de son envoi (renvoi après 45 s).
alter table jeton_utilisateur add column empreinte_code varchar(64);
alter table jeton_utilisateur add column code_envoye_le timestamp(6);

alter table jeton_utilisateur drop constraint ck_jeton_utilisateur_etape;
alter table jeton_utilisateur add constraint ck_jeton_utilisateur_etape check (
  (type = 'ETAPE_CONNEXION') = (etape is not null)
  and (etape is null
    or etape in ('CODE_TOTP', 'CODE_EMAIL', 'CHANGEMENT_MOT_DE_PASSE', 'ENROLEMENT_TOTP'))
);
alter table jeton_utilisateur add constraint ck_jeton_utilisateur_code check (
  (etape is not distinct from 'CODE_EMAIL') = (empreinte_code is not null)
  and (empreinte_code is null) = (code_envoye_le is null)
);
