-- Index unique défensif (dossier de conception §3.4) :
--   * une ligne CONFIRME porte son creneau_actif = creneau_id  → l'index refuse une 2e réservation
--     du même créneau (409 traduit au niveau applicatif) ;
--   * une ligne ANNULE porte creneau_actif = NULL              → les NULL sont distincts en SQL,
--     plusieurs annulations peuvent donc coexister et le créneau redevient réservable (scénario B).
-- Créé APRÈS le DDL Hibernate grâce à spring.jpa.defer-datasource-initialization=true.
CREATE UNIQUE INDEX IF NOT EXISTS ux_rdv_creneau_actif ON rendez_vous (creneau_actif);

-- Compteur partagé des références RDV-AAAA-NNNN : séquence en base, sûre sur N instances
-- (contrairement à un compteur JVM). Aucune ligne de rendez-vous n'est semée ici.
CREATE SEQUENCE IF NOT EXISTS seq_rdv_reference START WITH 1 INCREMENT BY 1;
