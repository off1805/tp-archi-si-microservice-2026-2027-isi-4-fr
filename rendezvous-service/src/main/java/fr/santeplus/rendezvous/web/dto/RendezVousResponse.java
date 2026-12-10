package fr.santeplus.rendezvous.web.dto;

import fr.santeplus.rendezvous.client.dto.CreneauDto;
import fr.santeplus.rendezvous.client.dto.PatientDto;
import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;

import java.time.Instant;

/**
 * Réponse de {@code POST /api/rendez-vous} et {@code DELETE /api/rendez-vous/{id}}
 * (dossier §3.3) : la fiche complète enrichie des données Patients / Praticiens
 * récupérées pendant l'opération.
 */
public record RendezVousResponse(
        Long id,
        String reference,
        Long patientId,
        Long creneauId,
        Long praticienId,
        StatutRendezVous statut,
        String motif,
        Instant dateReservation,
        Instant dateAnnulation,
        PatientResume patient,
        CreneauResume creneau) {

    /** Sous-ensemble Patient de l'événement §4.2. */
    public record PatientResume(Long id, String nom, String prenom) {
    }

    /** Sous-ensemble Créneau de l'événement §4.2. */
    public record CreneauResume(Long id, String date, String heure) {
    }

    /** Construction à partir de l'entité enrichie des données Feign de l'opération. */
    public static RendezVousResponse de(RendezVous rdv, PatientDto patient, CreneauDto creneau) {
        return new RendezVousResponse(
                rdv.getId(),
                rdv.getReference(),
                rdv.getPatientId(),
                rdv.getCreneauId(),
                rdv.getPraticienId(),
                rdv.getStatut(),
                rdv.getMotif(),
                rdv.getDateReservation(),
                rdv.getDateAnnulation(),
                patient == null ? null : new PatientResume(patient.id(), patient.nom(), patient.prenom()),
                creneau == null ? null : new CreneauResume(creneau.id(), creneau.date(), creneau.heure()));
    }
}
