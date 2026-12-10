package fr.santeplus.composite.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Réponse de GET /api/tableau-de-bord/patients/{id} (dossier de conception §5.2).
 *
 * <pre>
 * { "patient": {...},
 *   "prochainsRendezVous": [ {reference, statut, creneau:{date,heure}, praticien:{…}} ],
 *   "agregats": {"total":n,"confirmes":n,"annules":n},
 *   "sources": {"patients":"OK","rendezVous":"OK","praticiens":"DEGRADE"},
 *   "genereLe": "ISO-8601" }
 * </pre>
 *
 * @param sources état de chaque source amont : {@code OK} ou {@code DEGRADE}
 *                (isolation des pannes, cf. dossier §5.2)
 */
public record TableauDeBordDto(
        PatientDto patient,
        List<EntreeRendezVous> prochainsRendezVous,
        AgregatsDto agregats,
        Map<String, String> sources,
        Instant genereLe) {
}
