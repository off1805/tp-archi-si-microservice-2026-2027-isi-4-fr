# SantéPlus — Architecture de microservices (TP)

Migration progressive d'un monolithe de **prise de rendez-vous médicaux** vers une
architecture de microservices. Toutes les données sont **fictives**.

> **Livrables du TP** : `dossier-conception/` (Partie 1), le présent dépôt de code
> (Partie 2), ce README et les scénarios de test (`scripts/`).
> **Date de présentation : 11 décembre 2026.**

---

## 1. Contenu du dépôt

```
.
├── dossier-conception/          ← Partie 1 : architecture, modèles & contrats, traçabilité
├── docker-compose.yml           ← démarrage complet (infrastructure + services + client Web)
├── docker/postgres/             ← création des bases logiques (une par service)
├── pom.xml                      ← POM parent (agrégateur des 7 modules Java)
├── eureka-server/        :8761  registre de découverte                      (Dockerfile)
├── api-gateway/          :8080  passerelle : routage, JWT, rate-limit, CORS (Dockerfile)
├── patient-service/      :8081  fiches patients          → base patients_db   (Dockerfile)
├── praticien-service/    :8082  praticiens & créneaux    → base praticiens_db (Dockerfile)
├── rendezvous-service/   :8083  réservation / annulation → base rendezvous_db (Dockerfile, ×2)
├── notification-service/ :8084  consommateur RabbitMQ → courriel simulé + FCM → notifications_db
├── composite-service/    :8085  tableau de bord patient (agrégation REST, sans base)
├── frontend/             :4200  client Web Angular 22 (secrétariat + vue patient)  (Dockerfile)
└── scripts/                     scénarios A/B/C (PowerShell), collection Postman
```

* Chaque service qui persiste des données possède **sa propre base logique** :
  sous Docker, quatre bases PostgreSQL distinctes (`patients_db`, `praticiens_db`,
  `rendezvous_db`, `notifications_db`) ; en lancement local sans Docker, un fichier H2
  par service (`./data/<service>_db`). Aucune base n'est partagée entre services.
* **Aucun frontend côté serveur** : la passerelle n'héberge plus aucune page. Le client
  est une SPA Angular compilée en fichiers statiques, servie par nginx, qui n'appelle
  que `/api/**` → passerelle.

---

## 2. Prérequis

| Outil | Version | Usage |
|---|---|---|
| **Docker Desktop** (Compose v2) | 24+ | **seul prérequis** pour tout lancer |
| JDK | 17 ou 21 | lancement local sans Docker uniquement |
| Maven | 3.9+ | lancement local sans Docker uniquement |
| Node.js | 22.12+ / 24 | développement du client (`ng serve`) uniquement |

Ports publiés sur l'hôte : `4200`, `8080`, `8761`, `15672` (PostgreSQL et AMQP restent
internes au réseau Docker). Si un ancien conteneur `rabbitmq-tp` occupe déjà `15672`,
arrêtez-le (`docker stop rabbitmq-tp`) ou choisissez un autre port :
`$env:RABBITMQ_CONSOLE_PORT=15673; docker compose up -d`.

---

## 3. Démarrage avec Docker (recommandé)

```powershell
docker compose up -d --build
```

Le premier build télécharge les dépendances Maven/npm (quelques minutes). Les conteneurs
démarrent dans l'ordre grâce aux *healthchecks* : PostgreSQL + RabbitMQ + Eureka, puis
les services métier, puis la passerelle, puis le client Web.

```powershell
docker compose ps                 # tous les conteneurs doivent être « healthy »
docker compose logs -f notification-service
docker compose down               # arrêt (données conservées)
docker compose down -v            # arrêt + remise à zéro des bases et de RabbitMQ
```

| URL | Rôle |
|---|---|
| <http://localhost:4200> | **Client Web** Angular (secrétariat + vue patient) |
| <http://localhost:8080> | API Gateway (seul point d'entrée de l'API) |
| <http://localhost:8761> | Tableau de bord Eureka (on y voit **2 instances** de `RENDEZVOUS-SERVICE`) |
| <http://localhost:15672> | Console RabbitMQ — `tp` / `tp2026` |

> Après un démarrage, comptez ~30 s pour que la passerelle ait récupéré le registre
> Eureka : avant cela, elle peut répondre `503`.

Une image par service (`*/Dockerfile`, build multi-étapes Maven → JRE 21 Alpine) ;
le contexte de build est la racine du dépôt car le POM parent est nécessaire :

```powershell
docker build -f rendezvous-service/Dockerfile -t santeplus/rendezvous-service .
```

### Comptes de démonstration (mot de passe `demo`)

| Identifiant | Rôle |
|---|---|
| `secretariat` | SECRETARIAT — accès complet |
| `alice.dupont@example.fr` | PATIENT (id 1) |
| `karim.benali@example.fr` | PATIENT (id 2) |
| `lea.moreau@example.fr` | PATIENT **inactif** → connexion refusée |

La page de connexion propose ces comptes en un clic.

### Le client Web

* **Secrétariat** : tableau de bord (tuiles, prochains rendez-vous, créneaux libres,
  agenda de la semaine), rendez-vous (réservation, annulation, historique filtré par
  patient / statut / période, **bouton de démonstration du conflit 201 / 409**), fiches
  patients (création, modification, activation), praticiens et créneaux, journal des
  notifications.
* **Patient** : tableau de bord issu du **service composite** (fiche, prochains rendez-vous,
  agrégats, état des sources), prise de rendez-vous sur un créneau libre, annulation,
  historique sur une période avec filtre par statut. Le patient ne voit **que ses propres**
  données : la passerelle impose son identifiant (jeton JWT) et Rendez-vous vérifie
  l'appartenance (`403` sinon).

---

## 4. Paramètres FCM de test (Firebase Cloud Messaging)

`notification-service` fonctionne **sans** Firebase : l'envoi est simulé par défaut
(logs `[EMAIL SIMULÉ]` / `[FCM SIMULÉ]` et journal visible dans l'onglet *Notifications*).
Pour pousser une vraie notification sur un appareil de test (API FCM HTTP v1) :

1. Créer un projet sur <https://console.firebase.google.com> et noter son **identifiant**.
2. Installer une application de test sur l'appareil (par ex. l'exemple Firebase
   *messaging quickstart*) et récupérer le **jeton d'appareil** (FCM registration token).
3. Obtenir un **jeton d'accès OAuth2** d'un compte de service ayant le rôle
   *Firebase Cloud Messaging API Admin* (par ex. `gcloud auth print-access-token`).
4. Copier `.env.example` en `.env` et renseigner :

```dotenv
FCM_ACTIF=true
FCM_CLE_API=ya29.<jeton OAuth2>
FCM_PROJET_ID=<identifiant du projet Firebase>
FCM_APPAREIL_TEST=<jeton d'appareil de test>
```

5. `docker compose up -d notification-service` (le conteneur relit les variables).

Le message poussé indique que le rendez-vous a été mis à jour et invite le patient à
ouvrir son espace.

---

## 5. Scénarios de démonstration

Jeu de données initial : **2 patients actifs + 1 inactif**, **2 praticiens**,
**3 créneaux libres** (2026-12-07 09:00, 2026-12-07 10:30, 2026-12-08 14:00).
Tous les appels passent par la passerelle `http://localhost:8080`.

### A — Réserver puis consulter

```powershell
.\scripts\scenarios.ps1 -Scenario A
```

1. `POST /api/rendez-vous` via la passerelle → `201 Created`.
2. Client Web → connexion `alice.dupont@example.fr` : le tableau de bord (service
   composite) affiche le rendez-vous.
3. Notification : onglet *Notifications* du secrétariat, ou
   `docker compose logs notification-service` (`[EMAIL SIMULÉ]`, `[FCM SIMULÉ]`).

### B — Gérer un conflit puis annuler

```powershell
.\scripts\scenarios.ps1 -Scenario B
```

1. Deux `POST /api/rendez-vous` **simultanés** sur le même créneau → un `201`, l'autre
   **`409 Conflict`** (aussi depuis le client Web : *Rendez-vous → Lancer 2 requêtes*).
2. `DELETE /api/rendez-vous/{id}` → `200`, statut `ANNULE`, créneau **libéré**.
3. Nouveau `POST` sur le même créneau → `201`.

La protection repose sur l'index unique `rendez_vous(creneau_actif)` de la base
`rendezvous_db` : elle fonctionne **avec plusieurs instances**. Docker Compose lance
justement **deux répliques** de `rendezvous-service`, entre lesquelles la passerelle
répartit les requêtes (`lb://rendezvous-service`).

```powershell
.\scripts\concurrent.ps1          # 8 réservations simultanées → 1 × 201, 7 × 409
```

### C — Interrompre Notifications

```powershell
.\scripts\arreter-notifications.ps1     # docker compose stop notification-service
.\scripts\scenarios.ps1 -Scenario A     # confirme un rendez-vous ; RabbitMQ reste actif
# → console http://localhost:15672 → Queues → notification.rendez-vous : 1 message « Ready »
.\scripts\demarrer-notifications.ps1    # docker compose start notification-service
# → le message est consommé, le courriel est envoyé une seule fois (idempotence eventId)
```

Collection Postman équivalente : `scripts/postman_collection.json`.

---

## 6. Lancement sans Docker (développement)

```powershell
# RabbitMQ seul, dans Docker
docker run -d --name rabbitmq-tp -p 5672:5672 -p 15672:15672 `
  -e RABBITMQ_DEFAULT_USER=tp -e RABBITMQ_DEFAULT_PASS=tp2026 rabbitmq:4-management-alpine

.\scripts\demarrer.ps1            # build Maven + 7 services Java (bases H2 fichier)
cd frontend; npm install; npm start   # http://localhost:4200, /api relayé vers :8080
```

`ng serve` utilise `frontend/proxy.conf.json` pour relayer `/api` vers la passerelle.

---

## 7. Contrats REST (résumé)

Toutes les réponses d'erreur partagent la même enveloppe :
`{ timestamp, status, error, message, path }`.

| Service | Méthode & chemin | Succès | Erreurs utiles |
|---|---|---|---|
| Passerelle | `POST /api/auth/login` | `200` | `401` |
| Patients | `POST /api/patients` · `PUT /api/patients/{id}` | `201` / `200` | `400` `404` `409` |
| Patients | `GET /api/patients/{id}` | `200` | `404` |
| Patients | `PATCH /api/patients/{id}/statut?statut=` | `200` | `404` |
| Praticiens | `POST/GET/PUT /api/praticiens…` | `201/200` | `400` `404` `409` |
| Praticiens | `GET /api/creneaux?statut=&depuis=` · `GET /api/creneaux/{id}` | `200` | `404` |
| Praticiens | `POST /api/praticiens/{id}/creneaux` | `201` | `404` `409` |
| Rendez-vous | **`POST /api/rendez-vous`** | `201` | **`409` créneau pris** · `404` · `422` patient inactif · `403` · **`429`** quota |
| Rendez-vous | `DELETE /api/rendez-vous/{id}` | `200` | `403` `404` `409` |
| Rendez-vous | `GET /api/rendez-vous?patientId=&statut=&du=&au=` | `200` | `400` |
| Composite | `GET /api/tableau-de-bord/patients/{id}` | `200` | `403` `404` |
| Composite | `GET /api/tableau-de-bord/patients/{id}/rendez-vous?du=&au=&statut=` | `200` | `400` `404` |

**Événements RabbitMQ** — exchange topic `rendezvous.events`, routing keys
`rendez-vous.confirme` / `rendez-vous.annule`, file durable `notification.rendez-vous`
(binding `rendez-vous.#`, DLX `rendezvous.dlx` → `notification.rendez-vous.dlq`).
Charge utile dans `dossier-conception/02-modeles-et-contrats.md` ; l'idempotence repose sur
`eventId` (table `evenement_traite`).

---

## 8. Effet d'une panne — REST vs asynchrone

| | Appel REST (Rendez-vous → Patients) | Événement RabbitMQ (Rendez-vous → Notifications) |
|---|---|---|
| Fournisseur en panne | échec **immédiat** (`503`) | le message **reste en file**, rien n'est perdu |
| Utilisateur | la réservation échoue visiblement | la confirmation est **retardée**, pas perdue |
| Reprise | nouvelle tentative du client | **automatique** au redémarrage du consommateur |

Démonstration : `docker compose stop patient-service` puis une réservation → `503` ;
le scénario C montre le cas asynchrone.
