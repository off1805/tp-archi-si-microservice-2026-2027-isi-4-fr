-- Jeu de données fictif imposé par le TP (aucune donnée réelle).
-- MERGE ... KEY : opération idempotente, rejouable à chaque démarrage.

MERGE INTO praticien (matricule, nom, prenom, specialite, site_consultation, courriel, telephone, statut, created_at, updated_at)
KEY (matricule)
VALUES ('PR-1', 'Lefebvre', 'Marc', 'Cardiologie', 'Lyon-Centre', 'marc.lefebvre@example.fr', '0611223344', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

MERGE INTO praticien (matricule, nom, prenom, specialite, site_consultation, courriel, telephone, statut, created_at, updated_at)
KEY (matricule)
VALUES ('PR-2', 'Martin', 'Sophie', 'Dermatologie', 'Lyon-Nord', 'sophie.martin@example.fr', '0655667788', 'ACTIF', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Créneaux C-1 / C-2 / C-3 : clé métier (date, heure, praticien_id), ids résolus par sous-requête
-- (aucun id codé en dur — la table est en IDENTITY).

MERGE INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
KEY (date, heure, praticien_id)
VALUES (DATE '2026-12-07', '09:00', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-1'), CURRENT_TIMESTAMP);

MERGE INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
KEY (date, heure, praticien_id)
VALUES (DATE '2026-12-07', '10:30', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-2'), CURRENT_TIMESTAMP);

MERGE INTO creneau (date, heure, duree_min, statut, praticien_id, created_at)
KEY (date, heure, praticien_id)
VALUES (DATE '2026-12-08', '14:00', 30, 'LIBRE', (SELECT id FROM praticien WHERE matricule = 'PR-1'), CURRENT_TIMESTAMP);
