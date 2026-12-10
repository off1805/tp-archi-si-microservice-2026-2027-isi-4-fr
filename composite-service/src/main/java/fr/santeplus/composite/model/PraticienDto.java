package fr.santeplus.composite.model;

/**
 * Praticien tel que rendu par praticien-service (dossier de conception §2.3),
 * soit directement, soit imbriqué dans la ressource créneau.
 */
public record PraticienDto(
        Long id,
        String matricule,
        String nom,
        String prenom,
        String specialite,
        String siteConsultation,
        String courriel,
        String telephone,
        String statut) {
}
