# Partie 1 · Dossier de conception — 2. Modèles et contrats

> Chaque service possède **son architecture logique**, **son modèle de données** et **ses API**.
> Toutes les réponses d'erreur suivent l'enveloppe commune :
>
> ```json
> { "timestamp": "2026-12-03T10:15:00Z", "status": 409, "error": "Conflict",
>   "message": "Créneau déjà réservé", "path": "/api/rendez-vous", "traceId": "…" }
> ```

---

## 1. Service **Patients** — `patient-service` (`:8081`, base `patients_db`)

### 1.1 Architecture logique

```
patient-service
├── api        PatientController        (contrat REST)
├── service    PatientService           (règles : statut, unicité du courriel)
├── repository PatientRepository        (JPA)
├── model      Patient (entité)
└── client     PraticienClient?  non — ce service ne consomme personne
```
*Données possédées* : table `patient`. Aucune dépendance sortante.

### 1.2 Modèle de données

```
patient
├── id              BIGINT PK        (ex. 1)
├── matricule       VARCHAR(12) UNIQUE NOT NULL   (ex. "P-1")
├── nom             VARCHAR(80) NOT NULL
├── prenom          VARCHAR(80) NOT NULL
├── date_naissance  DATE NOT NULL
├── telephone       VARCHAR(20)
├── courriel        VARCHAR(120) UNIQUE NOT NULL
├── statut          ENUM(ACTIF, INACTIF) NOT NULL DEFAULT 'ACTIF'
├── created_at / updated_at  TIMESTAMP
```

### 1.3 API

| Méthode | Chemin | Entrées | Réponse type | Erreurs utiles |
|---|---|---|---|---|
| `POST` | `/api/patients` | `{matricule,nom,prenom,dateNaissance,telephone,courriel,statut}` | `201` + fiche | `400` champs invalides · `409` matricule/courriel déjà utilisé |
| `GET` | `/api/patients?statut=ACTIF&q=dup` | — | `200` `[fiche…]` | — |
| `GET` | `/api/patients/{id}` | — | `200` fiche | `404` introuvable |
| `PUT` | `/api/patients/{id}` | fiche complète | `200` fiche | `404` · `400` · `409` |
| `PATCH` | `/api/patients/{id}/statut` | `{statut:"INACTIF"}` | `200` fiche | `404` |

**Exemple — `GET /api/patients/1` → 200**
```json
{ "id": 1, "matricule": "P-1", "nom": "Dupont", "prenom": "Alice",
  "dateNaissance": "1990-04-12", "telephone": "0612345678",
  "courriel": "alice.dupont@example.fr", "statut": "ACTIF" }
```

---

## 2. Service **Praticiens** — `praticien-service` (`:8082`, base `praticiens_db`)

### 2.1 Architecture logique

```
praticien-service
├── api        PracticienController, CreneauController
├── service    PracticienService, CreneauService
├── repository PracticienRepository, CreneauRepository
└── model      Practicien, Creneau
```
*Données possédées* : `praticien`, `creneau`.

### 2.2 Modèle de données

```
praticien
├── id BIGINT PK · matricule VARCHAR(12) UNIQUE ("PR-1")
├── nom · prenom · specialite VARCHAR(60) · site_consultation VARCHAR(80)
├── courriel · telephone · statut ENUM(ACTIF,INACTIF)

creneau
├── id BIGINT PK                       (ex. 1)
├── date       DATE NOT NULL           (2026-12-07)
├── heure      TIME NOT NULL           (09:00)
├── duree_min  INT DEFAULT 30
├── praticien_id BIGINT FK → praticien
├── statut     ENUM(LIBRE, RESERVE, ANNULE)  DEFAULT 'LIBRE'
└── UNIQUE(date, heure, praticien_id)
```

> Le service *Rendez-vous* est **responsable de l'état de réservation** ; le champ `creneau.statut`
> n'est qu'un **miroir de confort** mis à jour par le service Praticiens sur notification
> explicite, il n'est jamais la source de vérité de la réservation.

### 2.3 API

| Méthode | Chemin | Entrées | Réponse | Erreurs |
|---|---|---|---|---|
| `POST` | `/api/praticiens` | `{matricule,nom,prenom,specialite,siteConsultation,courriel,telephone}` | `201` | `400` · `409` matricule |
| `GET` | `/api/praticiens?specialite=Cardiologie` | — | `200` `[praticien…]` | — |
| `GET` | `/api/praticiens/{id}` | — | `200` | `404` |
| `POST` | `/api/praticiens/{id}/creneaux` | `{date,heure,dureeMin}` | `201` créneau | `404` praticien · `409` créneau déjà présent |
| `GET` | `/api/praticiens/{id}/creneaux?depuis=&jusquau=&statut=LIBRE` | — | `200` `[creneau…]` | `404` |
| **`GET`** | **`/api/creneaux/{id}`** | — | `200` créneau | **`404`** — *consommé par Rendez-vous* |
| `GET` | `/api/creneaux?depuis=2026-12-07&jusquau=2026-12-08&statut=LIBRE` | — | `200` `[creneau…]` | — |

**Exemple — `GET /api/creneaux/1` → 200** *(utilisé par le service Rendez-vous)*
```json
{ "id": 1, "date": "2026-12-07", "heure": "09:00", "dureeMin": 30,
  "statut": "LIBRE",
  "praticien": { "id": 1, "matricule": "PR-1", "nom": "Lefebvre",
                 "prenom": "Marc", "specialite": "Cardiologie",
                 "siteConsultation": "Lyon-Centre" } }
```

---

## 3. Service **Rendez-vous** — `rendezvous-service` (`:8083`, base `rendezvous_db`)

### 3.1 Architecture logique

```
rendezvous-service
├── api        RendezVousController
├── service    ReservationService   ──┐
│             AnnulationService       ├─ orchestration + règle 409
│             HistoriqueService     ──┘
├── client     PatientClient   (REST → lb://PATIENT-SVC)
│              CreneauClient   (REST → lb://PRATICIEN-SVC)
├── repository RendezVousRepository (verrou pessimiste)
├── messaging  RendezVousEventPublisher (RabbitMQ)
└── model      RendezVous
```
*Données possédées* : table `rendez_vous`. Ce service est **le seul** à décider d'un état de
réservation.

### 3.2 Modèle de données

```
rendez_vous
├── id BIGINT PK · reference VARCHAR(20) UNIQUE  ("RDV-2026-0001")
├── patient_id   BIGINT NOT NULL     (id métier Patients — pas de FK inter-services)
├── creneau_id   BIGINT NOT NULL
├── praticien_id BIGINT NOT NULL     (dénormalisé pour l'historique)
├── motif        VARCHAR(200)
├── statut       ENUM(CONFIRME, ANNULE) NOT NULL  DEFAULT 'CONFIRME'
├── date_reservation TIMESTAMP
├── date_annulation   TIMESTAMP NULL
├── version      BIGINT  (optimistic lock @Version)
│
├── UNIQUE PARTIEL : UNIQUE(creneau_id) WHERE statut = 'CONFIRME'
└── INDEX : (patient_id, statut), (date_reservation)
```

### 3.3 API

| Méthode | Chemin | Entrées | Réponse | Erreurs |
|---|---|---|---|---|
| **`POST`** | **`/api/rendez-vous`** | `{patientId, creneauId, motif}` | **`201`** `{reference,statut,dateReservation,creneau,patient}` | **`409` créneau déjà réservé** · `404` patient ou créneau introuvable · **`422` patient inactif** · `400` corps invalide |
| **`DELETE`** | **`/api/rendez-vous/{id}`** | — | `200` `{statut:"ANNULE"}` | `404` · `409` déjà annulé |
| `GET` | `/api/rendez-vous/{id}` | — | `200` | `404` |
| `GET` | `/api/rendez-vous?patientId=&statut=&du=&au=` | query | `200` `[rdv…]` | `400` date invalide |
| `GET` | `/api/rendez-vous/creneau/{creneauId}` | — | `200` ou `204` | — |

**`POST /api/rendez-vous` — 201 Created**
```json
{ "id": 12, "reference": "RDV-2026-0012", "patientId": 1, "creneauId": 1,
  "praticienId": 1, "statut": "CONFIRME", "motif": "Contrôle annuel",
  "dateReservation": "2026-12-03T10:15:00Z",
  "creneau": { "date": "2026-12-07", "heure": "09:00" } }
```

**`POST /api/rendez-vous` — 409 Conflict** *(scénario B)*
```json
{ "timestamp": "2026-12-03T10:15:01Z", "status": 409, "error": "Conflict",
  "message": "Le créneau 1 est déjà réservé", "path": "/api/rendez-vous",
  "traceId": "a1b2c3" }
```

**Séquence de réservation**

```
Client        Gateway        RendezVous        Patients      Praticiens      RabbitMQ   Notifications
  │ POST /rdv    │               │                │              │               │            │
  ├─────────────►│ (rate-limit)  │                │              │               │            │
  │              ├──────────────►│                │              │               │            │
  │              │               ├─ GET /patients/1 ────────────►│ (lb://)       │            │
  │              │               │◄──────── 200 ACTIF ───────────┤               │            │
  │              │               ├─ GET /creneaux/1 ────────────────────────────►│            │
  │              │               │◄──────── 200 LIBRE ──────────────────────────┤            │
  │              │               │ [verrou row + INSERT unique] │               │            │
  │              │               ├─ publish rendez-vous.confirme ─────────────────────────────►│
  │◄────────────┤◄── 201 ───────┤                │              │               │  (async)  │
  │              │               │                │              │               │  courriel+FCM
```

### 3.4 Garantie 409 multi-instances

Implémentation retenue (cumul des trois verrous) :

1. `SELECT … FOR UPDATE` sur la ligne `creneau` (ou `@Version` + contrainte) ;
2. `UNIQUE(creneau_id) WHERE statut='CONFIRME'` ;
3. `catch (DataIntegrityViolationException) → Http 409`.

Vérification : `POST` simultané ×2 → `201` + `409`.

---

## 4. Service **Notifications** — `notification-service` (`:8084`)

### 4.1 Architecture logique

```
notification-service
├── messaging   RendezVousEventListener   (RabbitMQ @RabbitListener)
├── service     NotificationService
│               ├── EmailSimuleSender     (écrit dans logs + table email_envoye)
│               └── FcmPushSender          (FCM HTTP v1 / legacy, paramètres du README)
├── repository  EvenementTraiteRepository (idempotence)
└── model       EvenementTraite, EmailEnvoye
```
*Données possédées* : `evenement_traite`, `email_envoye` (seule base que ce service fait vivre).

### 4.2 Contenu des événements

Exchange **topic** `rendezvous.events` · **queue durable** `notification.rendez-vous`
· binding `rendez-vous.#`

| Routing key | Émis par | Déclenche |
|---|---|---|
| `rendez-vous.confirme` | `POST /api/rendez-vous` (après commit) | courriel **confirmation** + push |
| `rendez-vous.annule` | `DELETE /api/rendez-vous/{id}` (après commit) | courriel **annulation** + push |

```json
{
  "eventId": "6f1c9a80-2f3e-4a51-9f3a-1d2c3b4a5e67",
  "type": "RENDEZ_VOUS_CONFIRME",
  "occurredAt": "2026-12-03T10:15:00Z",
  "rendezVousId": 12,
  "reference": "RDV-2026-0012",
  "patient": { "id": 1, "nom": "Dupont", "prenom": "Alice",
               "courriel": "alice.dupont@example.fr", "telephone": "0612345678" },
  "creneau": { "id": 1, "date": "2026-12-07", "heure": "09:00" },
  "praticien": { "id": 1, "nom": "Lefebvre", "prenom": "Marc",
                 "specialite": "Cardiologie", "siteConsultation": "Lyon-Centre" },
  "motif": "Contrôle annuel"
}
```

* **`eventId`** : UUID généré à l'émission → **clé d'idempotence** du consommateur.
* Le consommateur tente `INSERT INTO evenement_traite(event_id)` ; si la contrainte échoue, le
  message a **déjà été traité** → accusé de réception sans rejeu (pas de double courriel).

### 4.3 Traitement et erreurs

| Étape | Comportement |
|---|---|
| Réception | `@RabbitListener` avec `acknowledge=AUTO` ; `prefetch=10` |
| Idempotence | `evenement_traite(event_id PK)` — ignore si déjà présent |
| Courriel simulé | journal structuré + table `email_envoye(to, subject, body, sent_at)` |
| FCM | POST `https://fcm.googleapis.com/…` ; en cas d'échec → **rejeu** (`rejecte, requeue=true`) |
| Poison message | après 5 tentatives → queue `notification.rendez-vous.dlq` (DLX) |

---

## 5. Service **composite** — `composite-service` (`:8085`, sans base)

### 5.1 Architecture logique

```
composite-service
├── api        TableauDeBordController
├── client     PatientClient, PracticienClient, RendezVousClient   (REST lb:// + WebClient)
├── service    DashboardService   (agrégation, dégradation gracieuse)
└── model      PatientDto, RendezVousDto, PraticienDto, DashboardDto
```
Aucune base propre : c'est un **service d'agrégation en lecture**.

### 5.2 API

| Méthode | Chemin | Entrées | Réponse | Erreurs |
|---|---|---|---|---|
| `GET` | `/api/tableau-de-bord/patients/{id}` | — | `200` `DashboardDto` | `404` patient |
| `GET` | `/api/tableau-de-bord/patients/{id}/rendez-vous?du=&au=&statut=` | query | `200` `{fiche, historique[]}` | `404` · `400` |

**`GET /api/tableau-de-bord/patients/1` → 200**
```json
{
  "patient": { "id": 1, "matricule": "P-1", "nom": "Dupont", "prenom": "Alice",
               "dateNaissance": "1990-04-12", "courriel": "alice.dupont@example.fr",
               "statut": "ACTIF" },
  "prochainsRendezVous": [
    { "reference": "RDV-2026-0012", "statut": "CONFIRME",
      "creneau": { "date": "2026-12-07", "heure": "09:00" },
      "praticien": { "nom": "Lefebvre", "prenom": "Marc",
                     "specialite": "Cardiologie", "siteConsultation": "Lyon-Centre" } }
  ],
  "agregats": { "total": 3, "confirmes": 2, "annules": 1 },
  "sources": { "patients": "OK", "rendezVous": "OK", "praticiens": "DEGRADE" },
  "genereLe": "2026-12-03T10:15:00Z"
}
```
> Si un service amont est en panne, le champ `sources` passe en `DEGRADE` et l'agrégation est
> renvoyée **partiellement** (prouve l'isolation des pannes).

---

## 6. Passerelle API — `api-gateway` (`:8080`)

| Élément | Détail |
|---|---|
| Routage | `/api/patients/**` → `lb://PATIENT-SVC` · `/api/praticiens/**`, `/api/creneaux/**` → `lb://PRATICIEN-SVC` · `/api/rendez-vous/**` → `lb://RENDEZVOUS-SVC` · `/api/tableau-de-bord/**` → `lb://COMPOSITE-SVC` |
| Client Web | Aucun : la SPA Angular (`frontend/`, conteneur nginx) appelle `/api/**` relayé vers la passerelle ; CORS autorisé pour `ng serve` (`:4200`) |
| Authentification | `POST /api/auth/login` → `{token, role, patientId}` ; filtre global : `Authorization: Bearer …` obligatoire sauf `/api/auth/**` |
| Isolation patient | rôle `PATIENT` → toute requête `patientId` est forcée à la valeur du jeton ; `403` sinon |
| Rate-limit | `POST /api/rendez-vous` : **10 requêtes / 10 s / IP** → `429` au-delà |
| Rate-limit | `GET /api/tableau-de-bord/**` : 60 req/10 s |

**`POST /api/auth/login`** — `{"identifiant":"alice.dupont@example.fr","motDePasse":"demo"}`
→ `200 {"token":"…","role":"PATIENT","patientId":1,"expire":…}`
Comptes de démonstration : `secretariat / demo` → rôle `SECRETARIAT` ; `alice.dupont@example.fr / demo` → rôle `PATIENT` (id 1).

---

## 7. Matrice des codes d'erreur (tous services)

| Code | Situation |
|---|---|
| `400` | Corps/query invalide (validation `jakarta.validation`) |
| `401` | Jeton absent ou expiré |
| `403` | Rôle insuffisant / patient accédant à la donnée d'un autre |
| `404` | Ressource inconnue (patient, créneau, rendez-vous) |
| **`409`** | **Créneau déjà réservé** · matricule/courriel dupliqué |
| `422` | Patient **inactif** (règle métier, mais la requête est bien formée) |
| `429` | Quota de réservation dépassé |
| `503` | Service amont indisponible (appel REST) — l'asynchrone, lui, ne rate pas |
