-- Jeu de données fictif imposé par le TP (aucune donnée réelle).
-- MERGE ... KEY : opération idempotente, rejouable à chaque démarrage.
-- created_at / updated_at sont NOT NULL dans le schéma JPA (les callbacks
-- JPA ne s'appliquent pas à du SQL brut, on les renseigne explicitement).

MERGE INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
KEY (matricule)
VALUES ('P-1', 'Dupont', 'Alice', DATE '1990-04-12', '0612345678', 'alice.dupont@example.fr', 'ACTIF',
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

MERGE INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
KEY (matricule)
VALUES ('P-2', 'Benali', 'Karim', DATE '1985-11-03', '0698765432', 'karim.benali@example.fr', 'ACTIF',
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Patient inactif : permet de démontrer le contrôle "patient actif" du service Rendez-vous (422).
MERGE INTO patient (matricule, nom, prenom, date_naissance, telephone, courriel, statut, created_at, updated_at)
KEY (matricule)
VALUES ('P-3', 'Moreau', 'Léa', DATE '1998-02-21', '0601020304', 'lea.moreau@example.fr', 'INACTIF',
        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
