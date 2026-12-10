package fr.santeplus.rendezvous.client.dto;

/**
 * Créneau tel que renvoyé par {@code GET /api/creneaux/{id}}
 * (dossier de conception §2.3). Les dates restent des chaînes ISO
 * ({@code "2026-12-07"}, {@code "09:00"}) pour ne dépendre d'aucun format
 * interne du service Praticiens.
 *
 * @param statut {@code LIBRE} / {@code RESERVE} / {@code ANNULE} (miroir de confort)
 */
public record CreneauDto(
        Long id,
        String date,
        String heure,
        Integer dureeMin,
        String statut,
        PraticienDto praticien) {
}
