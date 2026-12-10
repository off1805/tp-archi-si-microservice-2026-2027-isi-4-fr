package fr.santeplus.composite.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Créneau horaire tel que rendu par praticien-service
 * (GET /api/creneaux/{id}, dossier de conception §2.3).
 */
public record CreneauDto(
        Long id,
        LocalDate date,
        LocalTime heure,
        Integer dureeMin,
        String statut,
        PraticienDto praticien) {
}
