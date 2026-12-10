-- Jeu de données fictif (variante PostgreSQL, exécution docker compose).
-- ON CONFLICT DO NOTHING : opération idempotente, rejouable à chaque démarrage.

INSERT INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
VALUES ('P-1', 'Dupont', 'Alice', DATE '1990-04-12', '0612345678', 'alice.dupont@example.fr', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (matricule) DO NOTHING;

INSERT INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
VALUES ('P-2', 'Benali', 'Karim', DATE '1985-11-03', '0698765432', 'karim.benali@example.fr', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (matricule) DO NOTHING;

-- Patient inactif : démontre le contrôle "patient actif" du service Rendez-vous (422).
INSERT INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
VALUES ('P-3', 'Moreau', 'Léa', DATE '1998-02-21', '0601020304', 'lea.moreau@example.fr', 'INACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (matricule) DO NOTHING;
