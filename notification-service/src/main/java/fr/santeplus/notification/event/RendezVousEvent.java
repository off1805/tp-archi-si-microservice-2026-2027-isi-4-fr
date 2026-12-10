package fr.santeplus.notification.event;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Événement rendez-vous publié par le service Rendez-vous sur l'exchange topic
 * {@code rendezvous.events} (dossier de conception §4.2).
 *
 * <p>Le record correspond exactement au payload JSON émis :
 * {@code eventId, type, occurredAt, rendezVousId, reference, patient{…}, creneau{…},
 * praticien{…}, motif}. {@code eventId} (UUID) sert de clé d'idempotence.</p>
 */
public record RendezVousEvent(
        String eventId,
        String type,
        Instant occurredAt,
        Long rendezVousId,
        String reference,
        PatientEvt patient,
        CreneauEvt creneau,
        PraticienEvt praticien,
        String motif) {

    /** Fiche patient embarquée dans l'événement. */
    public record PatientEvt(Long id, String nom, String prenom, String courriel, String telephone) {
    }

    /** Créneau concerné : date ISO-8601 + heure au format {@code HH:mm}. */
    public record CreneauEvt(Long id, LocalDate date, LocalTime heure) {
    }

    /** Praticien concerné par le rendez-vous. */
    public record PraticienEvt(Long id, String nom, String prenom, String specialite, String siteConsultation) {
    }

    /** {@code true} si l'événement annonce une annulation ({@code RENDEZ_VOUS_ANNULE}). */
    public boolean estAnnulation() {
        return type != null && type.toUpperCase().contains("ANNULE");
    }
}
