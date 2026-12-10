package fr.santeplus.composite.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Réponse de GET /api/tableau-de-bord/patients/{id}/rendez-vous
 * (dossier de conception §5.2 : {@code {fiche, historique[]}} + agrégats).
 * Les filtres {@code du}, {@code au} et {@code statut} sont transmis à
 * rendezvous-service ; la liste {@code historique} reprend la même forme
 * d'entrée enrichie que {@code prochainsRendezVous}.
 */
public record HistoriquePatientDto(
        PatientDto patient,
        List<EntreeRendezVous> historique,
        AgregatsDto agregats,
        Map<String, String> sources,
        Instant genereLe) {
}
