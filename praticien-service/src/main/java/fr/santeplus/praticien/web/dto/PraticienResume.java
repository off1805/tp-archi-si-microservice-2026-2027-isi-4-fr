package fr.santeplus.praticien.web.dto;

/**
 * Résumé du praticien imbriqué dans les réponses créneau
 * (contrat §2.3 — consommé par le service Rendez-vous).
 */
public record PraticienResume(
        Long id,
        String matricule,
        String nom,
        String prenom,
        String specialite,
        String siteConsultation
) {
}
