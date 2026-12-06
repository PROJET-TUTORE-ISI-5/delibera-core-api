-- Amorçage minimal pour tester M3 en local (une école, id = 1).
-- À exécuter une fois sur la base du compose :
--   docker compose exec -T postgres psql -U delibera -d delibera < postman/setup-ecole-dev.sql

INSERT INTO ecole (
  id, verrou, cree_le, modifie_le, code, nom, sigle, statut,
  date_adhesion, double_authentification, fuseau_horaire
) VALUES (
  1, 0, NOW(), NOW(), 'SJI', 'Saint-Jean Ingénieur', 'SJI', 'ACTIVE',
  DATE '2026-09-01', false, 'Africa/Douala'
)
ON CONFLICT (code) DO NOTHING;

SELECT setval('ecole_seq', GREATEST((SELECT MAX(id) FROM ecole), 1) + 50, false);
