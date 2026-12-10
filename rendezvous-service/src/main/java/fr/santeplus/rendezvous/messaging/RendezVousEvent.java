package fr.santeplus.rendezvous.messaging;

import fr.santeplus.rendezvous.client.dto.CreneauDto;
import fr.santeplus.rendezvous.client.dto.PatientDto;
import fr.santeplus.rendezvous.client.dto.PraticienDto;
import fr.santeplus.rendezvous.domain.RendezVous;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement métier publié sur l'exchange topic {@code rendezvous.events}
 * (dossier de conception §4.2) — champs strictement conformes au contrat.
 *
 * @param eventId     UUID généré à l'émission → clé d'idempotence du consommateur
 * @param type        {@code RENDEZ_VOUS_CONFIRME} ou {@code RENDEZ_VOUS_ANNULE}
 * @param occurredAt  horodatage de l'émission
 * @param rendezVousId id de la ressource
 * @param reference   {@code RDV-2026-0001}
 * @param patient     fiche réduite Patients (repli : champs nuls si l'amont est en panne)
 * @param creneau     {@code {id, date, heure}}
 * @param praticien   identité professionnelle
 * @param motif       motif saisi à la réservation
 */
public record RendezVousEvent(
        String eventId,
        String type,
        Instant occurredAt,
        Long rendezVousId,
        String reference,
        Patient patient,
        Creneau creneau,
        Praticien praticien,
        String motif) {

    public static final String TYPE_CONFIRME = "RENDEZ_VOUS_CONFIRME";
    public static final String TYPE_ANNULE = "RENDEZ_VOUS_ANNULE";

    public record Patient(Long id, String nom, String prenom, String courriel, String telephone) {
    }

    public record Creneau(Long id, String date, String heure) {
    }

    public record Praticien(Long id, String nom, String prenom, String specialite, String siteConsultation) {
    }

    /**
     * Fabrique commune aux deux opérations : les données Patients / Praticiens sont
     * celles obtenues par Feign pendant l'opération (cache local de la méthode).
     *
     * @param type {@link #TYPE_CONFIRME} ou {@link #TYPE_ANNULE}
     */
    public static RendezVousEvent creer(String type, RendezVous rdv, PatientDto patient, CreneauDto creneau) {
        PraticienDto pr = creneau == null ? null : creneau.praticien();
        return new RendezVousEvent(
                UUID.randomUUID().toString(),
                type,
                Instant.now(),
                rdv.getId(),
                rdv.getReference(),
                patient == null ? null : new Patient(patient.id(), patient.nom(), patient.prenom(),
                        patient.courriel(), patient.telephone()),
                creneau == null ? null : new Creneau(creneau.id(), creneau.date(), creneau.heure()),
                pr == null ? null : new Praticien(pr.id(), pr.nom(), pr.prenom(),
                        pr.specialite(), pr.siteConsultation()),
                rdv.getMotif());
    }
}
