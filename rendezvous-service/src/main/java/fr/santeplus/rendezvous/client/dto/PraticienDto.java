package fr.santeplus.rendezvous.client.dto;

/**
 * Identité professionnelle du praticien rattaché à un créneau
 * (dossier de conception §2.3, nœud {@code praticien}).
 */
public record PraticienDto(
        Long id,
        String matricule,
        String nom,
        String prenom,
        String specialite,
        String siteConsultation) {
}
