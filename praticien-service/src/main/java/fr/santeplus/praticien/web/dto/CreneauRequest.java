package fr.santeplus.praticien.web.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Corps d'une création de créneau {@code POST /api/praticiens/{id}/creneaux}.
 * {@code dureeMin} est optionnel : 30 minutes par défaut (§2.2).
 */
public record CreneauRequest(
        @NotNull(message = "date obligatoire") LocalDate date,

        @NotNull(message = "heure obligatoire") LocalTime heure,

        Integer dureeMin
) {
    public int dureeOuDefaut() {
        return dureeMin == null ? 30 : dureeMin;
    }
}
