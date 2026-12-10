# Partie 1 · Dossier de conception — 3. Traçabilité des exigences

> Chaque exigence du sujet est reliée à son implémentation concrète dans le dépôt.
> Document destiné à la **soutenance du 11 décembre 2026**.

---

## 1. Microservices de la première version

| # | Exigence du sujet | Où c'est implémenté |
|---|---|---|
| 1 | **Patients** : créer, mettre à jour, consulter les fiches (id, nom, prénom, date de naissance, téléphone, courriel, statut actif/inactif) | `patient-service` · entité `Patient` · `PatientController` · `PatientService` (unicité matricule/courriel) |
| 2 | **Praticiens** : fiches, spécialité, site de consultation, créneaux proposés (id, date, heure, praticien) | `praticien-service` · entités `Praticien`, `Creneau` · contrainte `UNIQUE(date, heure, praticien_id)` |
| 3 | **Rendez-vous** : réserver, annuler, consulter l'historique ; vérifier patient **actif** et créneau **existant** ; un créneau = un seul RDV confirmé ; l'annulation libère le créneau ; ce service est **responsable de l'état de réservation** | `rendezvous-service` · `ReservationService`, `AnnulationService`, `HistoriqueService` · colonne `creneau_actif` unique · `DELETE` repasse l'état à `ANNULE` et remet `creneau_actif` à `NULL` |
| 4 | **Règle métier à démontrer** : deux réservations simultanées → 1 succès + **HTTP 409**, sur **plusieurs instances** | `rendezvous-service` : index unique `ux_rdv_creneau_actif` + capture de `DataIntegrityViolationException` → 409. Vérifié en live : 5 requêtes simultanées → **1×201 + 4×409**. Test dédié : `scripts/concurrent.ps1 -Instances 2` |

## 2. Services transversaux

| # | Exigence | Où c'est implémenté |
|---|---|---|
| 5 | **Notifications** : consommer `RendezVousConfirme` / `RendezVousAnnule` depuis RabbitMQ, courriel simulé + **FCM** vers un appareil de test, message invitant à ouvrir l'espace | `notification-service` · `RendezVousEventListener` (`@RabbitListener`) · `EmailSimuleSender` · `FcmPushSender` (activable : `notification.fcm.*`) |
| 6 | **Service composite** : tableau de bord = fiche + prochains rendez-vous + praticiens, appel REST vers les 3 services, historique sur une **période** avec **filtre par statut** | `composite-service` · `DashboardService` · `GET /api/tableau-de-bord/patients/{id}` et `…/rendez-vous?du=&au=&statut=` · **sans base propre** |
| 7 | **Passerelle API** : routage, **authentification**, **limite de débit sur la réservation** | `api-gateway` · routes `lb://…` · `AuthGlobalFilter` (JWT HS256) · `RateLimitGlobalFilter` (10 req/10 s sur `POST /api/rendez-vous` → **429**) |
| 8 | **Interface Web minimale secrétariat + vue patient, toutes deux via la passerelle** | `frontend/` (SPA Angular 22, conteneur nginx séparé, appels `/api/**` → passerelle) · rôles `SECRETARIAT` / `PATIENT` |
| 9 | **Le patient consulte uniquement ses propres rendez-vous** | `AuthGlobalFilter.controlerAccesPatient` : 403 si l'identifiant de la ressource diffère du claim `patientId` ; réécriture systématique du paramètre `patientId` de l'URL |

## 3. Échanges entre services

| Exigence | Implémentation |
|---|---|
| **Synchrone REST** lors d'une réservation : Rendez-vous vérifie le patient et le créneau | `client/PatientClient`, `client/CreneauClient` (OpenFeign, `lb://patient-service`, `lb://praticien-service`) |
| **Le composite utilise REST** pour construire le tableau de bord | `composite-service/client/*` (4 clients Feign) |
| **Asynchrone RabbitMQ** : publication après enregistrement, traitement ultérieur | `messaging/RendezVousEventPublisher` + `@TransactionalEventListener(phase = AFTER_COMMIT)` — l'événement n'est émis qu'après validation de la transaction |
| **Identifiant d'événement** | champ `eventId` (UUID) dans `RendezVousEvent` |
| **Éviter un second envoi si le même événement est reçu deux fois** | table `evenement_traite(event_id PK)` : insertion d'abord, envoi ensuite ; en cas d'échec de l'insertion → « doublon ignoré ». **Vérifié en live** : re-publication d'un même `eventId` → journal inchangé |
| RabbitMQ décourage le traitement en attente | file durable `notification.rendez-vous`, messages persistants, exchange topic `rendezvous.events`, binding `rendez-vous.#`, DLQ après 5 tentatives |

## 4. Objectifs pédagogiques du sujet

| Objectif | Réponse |
|---|---|
| **Définir les frontières des services et leur propriété des données** | `01-architecture.md` §2 (tableau propriétaire/donnée) ; chaque service a **sa propre base logique** : `patients_db`, `praticiens_db`, `rendezvous_db`, `notifications_db` sur PostgreSQL (Docker) — H2 fichier `./data/<service>_db` en lancement local |
| **Concevoir leurs modèles et leurs contrats REST** | `02-modeles-et-contrats.md` §1–§6 (modèle + méthode/chemin/entrées/exemple/codes d'erreur) |
| **Découverte de services avec Eureka** | `eureka-server` (8761), les 6 autres s'y enregistrent, la passerelle route par nom de service |
| **Passerelle API** | `api-gateway` (8080), unique point d'entrée |
| **RabbitMQ** | exchange topic + queue durable + idempotence + DLQ |
| **Envoi de test avec FCM** | `FcmPushSender` avec paramètres documentés (README §2) ; mode simulé par défaut pour fonctionner sans Firebase |
| **Expliquer l'effet d'une panne sur un appel REST et sur un traitement asynchrone** | `01-architecture.md` §3.3 et `README.md` §7 (tableau comparatif) + démonstration **scénario C** |

## 5. Livrables du TP

| Livrable demandé | Emplacement |
|---|---|
| Dossier de conception (architecture + schéma + modèles/contrats/événements) | `dossier-conception/01-architecture.md`, `02-modeles-et-contrats.md`, `03-tracabilite.md` |
| Dépôt de code | les 7 modules Maven + POM parent |
| README (prérequis, paramètres FCM, commandes de démarrage) | `README.md` |
| Collection Postman **ou** commandes curl | `scripts/postman_collection.json` **et** `scripts/scenarios.ps1` / `scenarios` en curl dans le README |
| Scénarios de test A / B / C | `scripts/scenarios.ps1 -Scenario A\|B\|C`, `scripts/concurrent.ps1`, `scripts/arreter-notifications.ps1` |
| Jeu de données : 2 patients, 2 praticiens, 3 créneaux | `patient-service/data.sql` (P-1, P-2 + P-3 inactif), `praticien-service/data.sql` (PR-1, PR-2 + C-1, C-2, C-3) |

## 6. Démonstrations prévues le 11 décembre

| Scénario | Commande | Preuve attendue |
|---|---|---|
| **A** — Réserver puis consulter | `.\scripts\scenarios.ps1 -Scenario A` | `201` → tableau de bord du patient (composite) → `[EMAIL SIMULÉ]` + `[FCM SIMULÉ]` dans le journal |
| **B** — Conflit puis annulation | `.\scripts\scenarios.ps1 -Scenario B` | un `201` + un **`409`** → `DELETE` `200` → nouvelle réservation `201` |
| **C** — Interrompre Notifications | `.\scripts\arreter-notifications.ps1` puis A | message **en attente** dans la file RabbitMQ → redémarrage → envoi **une seule fois** |
| Multi-instances (bonus) | `.\scripts\concurrent.ps1 -Instances 2` | la règle 409 tient avec 2 instances de `rendezvous-service` |
