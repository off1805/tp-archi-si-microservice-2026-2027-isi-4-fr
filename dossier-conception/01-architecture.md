# TP Architecture de microservices dans la santé
## SantéPlus — Gestion des rendez-vous médicaux
### Partie 1 · Dossier de conception — 1. Architecture

> **Auteur** : Groupe de 3 — TP Microservices 2026
> **Date de présentation** : 11 décembre 2026
> **Contrainte** : toutes les données utilisées sont fictives.

---

## 1. Contexte et problème

Le centre médical **SantéPlus** exploite aujourd'hui une application **monolithique** qui cumule
l'enregistrement des patients, la gestion des disponibilités des praticiens et la planification des
rendez-vous. Deux symptômes sont observés :

| Symptôme | Cause racine dans le monolithe |
|---|---|
| Ralentissement à l'ouverture des créneaux | Toutes les requêtes (secrétariat + portail patient) passent par le **même** livrable et la **même** base |
| Déploiement risqué des rappels mobiles | L'ajout d'une fonctionnalité de notification oblige à **retester et redéployer** la prise de rendez-vous |

**Objectif de la migration** : faire monter en charge la réservation *indépendamment* des autres
fonctions, limiter l'impact des pannes et ouvrir le système à plusieurs canaux.

**Périmètre de la v1** : la gestion **administrative** des rendez-vous (pas de facturation, pas de
dossier clinique).

---

## 2. Décomposition en microservices et frontières

Chaque service est **propiétaire de ses données** : aucun autre service n'accède directement à sa
base. Toute donnée transite par un contrat REST ou un événement.

```
┌───────────────────────────────  CANAUX  ───────────────────────────────┐
│   Client Web Angular 22 (SPA, conteneur nginx :4200)                  │
│   · vue Secrétariat            · vue Patient                          │
└───────────────────────────────┬───────────────────────────────────────┘
                                │  HTTPS + JWT  (tous les flux passent
                                │                par la passerelle)
                                ▼
                 ┌──────────────────────────────┐
                 │        API GATEWAY  :8080     │  ← Point d'entrée unique
                 │  routage · authentification   │
                 │  rate-limit POST /rendez-vous │
                 │  (aucune ressource Web)       │
                 └──────┬───────────┬────────────┘
        ┌────────────────┘           └─────────────────┐
        │ REST synchrone                              │ REST synchrone
        ▼                                             ▼
┌───────────────┐  ┌────────────────┐  ┌───────────────────────────┐
│ PATIENT-SVC   │  │ PRATICIEN-SVC  │  │  COMPOSITE-SVC  :8085     │
│    :8081      │  │    :8082       │  │  Tableau de bord patient   │
│ fiches admin. │  │ praticiens +   │  │  agrège Patients +         │
│               │  │ créneaux       │  │  Praticiens + Rendez-vous  │
└───────┬───────┘  └───────┬────────┘  └─────────────┬─────────────┘
        │                  │                         │  REST (×3)
        ▼                  ▼                         ▼
┌─────────────┐   ┌──────────────┐   ┌──────────────────────────────┐
│ patients_db │   │praticiens_db │   │        RENDEZVOUS-SVC :8083  │
│ (PostgreSQL)│   │ (PostgreSQL) │   │  réservation · annulation ·  │
└─────────────┘   └──────────────┘   │  historique (état de résa.)  │
                                     └──────────┬───────────────────┘
                                                │ UPDATE (état)
                                                ▼
                                     ┌──────────────────────────────┐
                                     │        rendezvous_db        │
                                     │ UNIQUE(creneau_id) si CONF.  │
                                     └──────────────────────────────┘
                                                │
                          publication (après commit)
                                                ▼
        ════════════════════  RABBITMQ  ════════════════════
        exchange topic: rendezvous.events
        routing : rendez-vous.confirme | rendez-vous.annule
                        │                      │
                        └──────────┬───────────┘
                                   ▼
                     ┌──────────────────────────┐
                     │  NOTIFICATION-SVC :8084  │
                     │  file: notification.rdvs │
                     │  idempotence (eventId)   │
                     └────┬────────────────┬────┘
                          │                │
                 courriel simulé      FCM (appareil de test)
                 (log / boîte)        ← paramètres FCM du README

════════════════════  DÉCOUVERTE DE SERVICES  ════════════════════
        EUREKA SERVER :8761  ←  s'enregistrent : patient, praticien,
                                rendezvous, notification, composite, gateway
```

### 2.1 Pourquoi ces frontières ?

| Service | Responsabilité (une seule raison de changer) | Propriétaire des données |
|---|---|---|
| **Patients** | Fiche administrative d'un patient | `patients` |
| **Praticiens** | Identité professionnelle + planning des créneaux | `praticiens`, `creneaux` |
| **Rendez-vous** | **État de réservation** d'un créneau (seul à décider) | `rendez_vous` |
| **Notifications** | Diffusion des messages vers les canaux (e-mail, mobile) | `evenement_traite` (idempotence) |
| **Composite** | Agrégation en lecture pour le tableau de bord | *(aucune — service sans état)* |
| **Passerelle** | Entrée transverse : routage, auth, quota | `session_token` |

**Règle de découplage** : *Rendez-vous* ne lit jamais `patients_db` ni `praticiens_db` ; il les
interroge en REST. Réciproquement, *Patients* et *Praticiens* ne connaissent pas l'existence de
*Rendez-vous*.

---

## 3. Flux d'échanges entre services

### 3.1 Synchrone (REST)

| Cas | Appelant → Fournisseur | But |
|---|---|---|
| Réservation | Rendez-vous → Patients `GET /api/patients/{id}` | Vérifier que le patient est **actif** |
| Réservation | Rendez-vous → Praticiens `GET /api/creneaux/{id}` | Vérifier que le créneau **existe** et est libre |
| Tableau de bord | Composite → Patients, Praticiens, Rendez-vous | Construire la vue agrégée |
| Interface | Gateway → chaque service | Routage unique |

**Format d'erreur commun** (tous les services) :

```json
{ "timestamp": "2026-12-03T10:15:00Z", "status": 409,
  "error": "Conflict", "message": "Créneau déjà réservé",
  "path": "/api/rendez-vous", "traceId": "8f3c..." }
```

### 3.2 Asynchrone (RabbitMQ)

```
Rendez-vous ── publish ──► exchange "rendezvous.events" (topic)
                              │  routing-key: rendez-vous.confirme
                              │  routing-key: rendez-vous.annule
                              ▼
                    binding "notification.#"
                              ▼
                    queue "notification.rendez-vous"   (durable)
                              ▼
                 NOTIFICATION-SVC (consommateur, prefetch=10)
                     ├─ contrôle eventId déjà traité → sinon ignore
                     ├─ courriel simulé (log structuré)
                     └─ push FCM vers l'appareil de test
```

* **Publication après commit** : l'événement n'est émis qu'une fois la transaction DB validée,
  pour ne jamais annoncer un rendez-vous qui n'existe pas.
* **Durabilité** : exchange et queue durables ; message en mode `PERSISTENT`.
* **Idempotence** : table `evenement_traite(event_id PRIMARY KEY)` — un double livraison est ignoré
  (scénario C : rejeu après redémarrage).
* **Reprise** : si *Notifications* est arrêté, RabbitMQ conserve les messages ; au redémarrage le
  consommateur reprend (scénario C).

### 3.3 Effet d'une panne — comparaison REST vs asynchrone

| | Appel REST synchrone | Traitement asynchrone (RabbitMQ) |
|---|---|---|
| **Fournisseur en panne** | L'appelant reçoit une erreur **immédiate** (`503`/`500`) et doit décider : repli ou échec de l'usage | Le producteur **réussit** : le message reste dans la file |
| **Données** | Aucun état transmis tant que le service n'est pas revenu | Aucune perte : la file fait office de **tampon** |
| **Expérience utilisateur** | La réservation échoue visiblement si *Patients/Praticiens* est indisponible | Le patient reçoit sa confirmation **même si** *Notifications* est en panne (retard, pas de perte) |
| **Reprise** | Nouvelle tentative du client (retry + idempotence) | Reprise **automatique** au redémarrage du consommateur |
| **Risque** | Propagation de la panne en cascade (*circuit breaker*) | Accumulation en file → surveiller la profondeur |

**Conséquence d'architecture** : le chemin critique de la réservation est *synchrone* (il faut
garantir l'état du créneau), tandis que la **notification est décorrelée** — c'est exactement ce que
le monolithe ne permettait pas.

---

## 4. Règle métier à démontrer : réservation concurrente → HTTP 409

**Énoncé** : deux patients demandent *simultanément* le même créneau ; une réservation réussit,
l'autre reçoit **HTTP 409**. La protection doit fonctionner **sur plusieurs instances** du service
Rendez-vous.

### 4.1 Mécanisme choisi

**Contrainte d'architecture** : le créneau appartient au service *Praticiens* (`praticiens_db`).
*Rendez-vous* n'a donc **pas le droit** d'y poser un verrou `SELECT … FOR UPDATE` — ce serait une
atteinte à la propriété des données. La garantie doit être portée par la base de *Rendez-vous*,
qui est partagée par toutes ses instances.

La garantie est placée **au plus près de la donnée**, donc elle est valable quel que soit le nombre
d'instances (l'état partagé est la base, pas la JVM) :

1. **Contrainte d'intégrité en base** — colonne de liaison *partielle* :

   ```sql
   -- vaut creneau_id si le RDV est CONFIRME, NULL s'il est annulé
   CREATE UNIQUE INDEX ux_rdv_creneau_actif ON rendez_vous (creneau_actif);
   ```

   Les valeurs `NULL` sont distinguees dans un index unique : plusieurs rendez-vous **annulés**
   peuvent donc référencer le même créneau (le créneau reste réutilisable après annulation,
   exigé par le scénario B), alors qu'une **seconde** réservation confirmée échoue sur l'index →
   traduite en **409**.

2. **Verrou applicatif sur l'écriture** : l'insertion est réalisée dans une transaction ; la
   contrainte est évaluée **par le moteur SQL au moment de l'insertion**, ce qui est atomique
   quel que soit le nombre d'instances du service.

3. **Contrôle applicatif en deux temps** : vérification `créneau libre ?` (REST vers *Praticiens*)
   → insertion → capture de `DataIntegrityViolationException` → **`409 CONFLICT`**.

4. **`@Version` (optimistic locking)** sur `rendez_vous` pour les mises à jour d'état (annulation),
   afin d'éviter une perte de mise à jour si deux annulations arrivent en même temps.

> On ne peut **pas** verrouiller la ligne de créneau depuis *Rendez-vous* : la source de vérité de
> l'*état de réservation* est `rendezvous_db`, celle de l'*existence* du créneau est `praticiens_db`.
> C'est précisément la frontière de service qui impose ce choix.

### 4.2 Pourquoi ça marche sur N instances ?

```
 instance A ─┐                       ┌── instance B ─┐
   POST /api/rendez-vous (creneau 7) │   POST /api/rendez-vous (creneau 7)
             ▼                       ▼
        ┌───────────────────────────────────┐
        │         rendezvous_db            │   ← UNIQUE ÉTAT PARTAGÉ
        │  verrou row sur créneau 7         │
        │  A insère CONFIRME  →  201        │
        │  B attend → déverrouille →        │
        │  voit CONFIRME →  409 CONFLICT    │
        └───────────────────────────────────┘
```

La mutualisation n'est **pas** faite par un `synchronized` ni par un cache local (invalide dès deux
instances) : elle repose sur la **base de données partagée**, seule source de vérité.

### 4.3 Sémantique d'annulation

`DELETE /api/rendez-vous/{id}` → le rendez-vous passe à `ANNULE`, le créneau est **libéré** (l'index
unique ne s'applique plus), l'événement `RendezVousAnnule` est publié. Une **nouvelle** réservation
devient alors possible (scénario B).

---

## 5. Découverte de services, passerelle et sécurité

| Élément | Choix | Rôle dans le TP |
|---|---|---|
| **Eureka** (`:8761`) | Registre de services | Les 5 services et la passerelle s'y enregistrent ; la passerelle route par **nom de service** (`lb://RENDEZVOUS-SVC`) |
| **API Gateway** (`:8080`) | Spring Cloud Gateway | Point d'entrée **unique** de l'API ; n'héberge aucune interface (le client Angular est un conteneur séparé qui ne parle qu'à la passerelle) |
| **Authentification** | Jeton JWT signé (HS256) émis par `POST /api/auth/login` | Rôles `SECRETARIAT` et `PATIENT` ; filtre global de la passerelle |
| **Isolation patient** | Claim `patientId` dans le jeton | Le patient n'accède qu'à **ses propres** rendez-vous (le paramètre `patientId` de l'URL est ignoré/forcé) |
| **Rate-limit** | Fenêtre glissante en mémoire sur `POST /api/rendez-vous` | Protège la réservation (le point de contention historique) |
| **RabbitMQ** (`:5672**) | Brooker de messagerie | Découple Rendez-vous et Notifications |
| **FCM** | Firebase Cloud Messaging | Push vers un appareil de test ; paramètres documentés dans le README |

> Le rate-limiter est volontairement **en mémoire** (Bucket4j / filtre maison) : le TP n'impose pas
> Redis, et cela évite une dépendance infrastructure supplémentaire. En production, on le passerait
> en store partagé (Redis) pour qu'il soit cohérent entre instances de la passerelle.

---

## 6. Jeu de données fictif (imposé)

| Patients | Praticiens | Créneaux |
|---|---|---|
| `P-1` Alice **Dupont**, 1990-04-12, 06 12 34 56 78, alice.dupont@example.fr, **ACTIF** | `PR-1` Dr Marc **Lefebvre**, Cardiologie, Site Lyon-Centre | `C-1` 2026-12-07 09:00 — Dr Lefebvre |
| `P-2` Karim **Benali**, 1985-11-03, 06 98 76 54 32, karim.benali@example.fr, **ACTIF** | `PR-2` Dr Sophie **Martin**, Dermatologie, Site Lyon-Nord | `C-2` 2026-12-07 10:30 — Dr Martin |
| *(+ `P-3` inactif pour illustrer le contrôle de statut)* | | `C-3` 2026-12-08 14:00 — Dr Lefebvre |

---

## 7. Plan des livrables

| Partie | Livrable | Où |
|---|---|---|
| 1 | Schéma d'architecture + flux | ce document |
| 1 | Modèles, contrats REST, événements | `02-modeles-et-contrats.md` |
| 2 | Services Spring Boot + Eureka + Gateway + RabbitMQ | dépôt de code |
| 2 | Vues secrétariat & patient (Angular 22, via passerelle) | `frontend/` |
| 2 | Conteneurisation (un Dockerfile par service + compose) | `*/Dockerfile` · `docker-compose.yml` |
| 2 | README (prérequis, FCM, commandes) | `README.md` |
| 2 | Scénarios A/B/C (curl + Postman) | `scripts/scenarios.sh` · `postman_collection.json` |
