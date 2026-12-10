package fr.santeplus.rendezvous.client.dto;

/**
 * Fiche réduite d'un patient, telle que renvoyée par {@code GET /api/patients/{id}}
 * (dossier de conception §1.3). Les champs inutiles au service Rendez-vous sont ignorés.
 *
 * @param statut {@code ACTIF} / {@code INACTIF}
 */
public record PatientDto(
        Long id,
        String nom,
        String prenom,
        String courriel,
        String telephone,
        String statut) {
}
