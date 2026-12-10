package fr.santeplus.rendezvous.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de {@code POST /api/rendez-vous} (dossier §3.3) :
 * {@code {patientId, creneauId, motif}}. Le reste (référence, statut, dates,
 * {@code creneau_actif}) est calculé par le service.
 */
public record RendezVousRequest(
        @NotNull(message = "patientId obligatoire")
        Long patientId,

        @NotNull(message = "creneauId obligatoire")
        Long creneauId,

        @NotBlank(message = "motif obligatoire")
        @Size(max = 200, message = "motif : 200 caractères max")
        String motif) {
}
