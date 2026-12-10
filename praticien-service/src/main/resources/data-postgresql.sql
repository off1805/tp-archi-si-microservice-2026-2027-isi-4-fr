-- Jeu de données fictif (variante PostgreSQL, exécution docker compose).
-- ON CONFLICT DO NOTHING : opération idempotente, rejouable à chaque démarrage.

INSERT INTO praticien (matricule, nom, prenom, specialite, site_consultation, courriel, telephone, statut, created_at, updated_at)
VALUES ('PR-1', 'Lefebvre', 'Marc', 'Cardiologie', 'Lyon-Centre', 'marc.lefebvre@example.fr', '0611223344', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (matricule) DO NOTHING;

INSERT INTO praticien (matricule, nom, prenom, specialite, site_consultation, courriel, telephone, statut, created_at, updated_at)
VALUES ('PR-2', 'Martin', 'Sophie', 'Dermatologie', 'Lyon-Nord', 'sophie.martin@example.fr', '0655667788', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (matricule) DO NOTHING;

-- Créneaux C-1 / C-2 / C-3 : clé métier (date, heure, praticien_id).
INSERT INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
VALUES (DATE '2026-12-07', TIME '09:00', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-1'), CURRENT_TIMESTAMP)
ON CONFLICT (date, heure, praticien_id) DO NOTHING;

INSERT INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
VALUES (DATE '2026-12-07', TIME '10:30', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-2'), CURRENT_TIMESTAMP)
ON CONFLICT (date, heure, praticien_id) DO NOTHING;

INSERT INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
VALUES (DATE '2026-12-08', TIME '14:00', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-1'), CURRENT_TIMESTAMP)
ON CONFLICT (date, heure, praticien_id) DO NOTHING;
