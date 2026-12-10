-- Une base logique par microservice persistant (aucune base partagée).
-- Exécuté une seule fois, à la création du volume PostgreSQL.
CREATE DATABASE patients_db;
CREATE DATABASE praticiens_db;
CREATE DATABASE rendezvous_db;
CREATE DATABASE notifications_db;
