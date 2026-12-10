package fr.santeplus.composite.model;

import java.time.Instant;

/**
 * Rendez-vous tel que rendu par rendezvous-service
 * (GET /api/rendez-vous, dossier de conception §3.3).
 */
public record RendezVousDto(
        Long id,
        String reference,
        Long patientId,
        Long creneauId,
        Long praticienId,
        String motif,
        String statut,
        Instant dateReservation,
        Instant dateAnnulation,
        CreneauDto creneau) {
}
