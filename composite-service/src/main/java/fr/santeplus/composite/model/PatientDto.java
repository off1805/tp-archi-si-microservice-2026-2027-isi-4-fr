package fr.santeplus.composite.model;

import java.time.LocalDate;

/**
 * Fiche patient telle que rendue par patient-service (dossier de conception §1.3).
 * Le champ {@code statut} est conservé en chaîne (ACTIF / INACTIF) pour ne pas
 * coupler le composite au modèle interne du service Patients.
 */
public record PatientDto(
        Long id,
        String matricule,
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String courriel,
        String telephone,
        String statut) {
}
