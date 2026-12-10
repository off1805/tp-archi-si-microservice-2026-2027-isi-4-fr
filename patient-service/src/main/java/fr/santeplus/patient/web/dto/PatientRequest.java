package fr.santeplus.patient.web.dto;

import fr.santeplus.patient.domain.StatutPatient;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Corps d'une création / mise à jour de fiche patient.
 * Les champs {@code id}, {@code createdAt} et {@code updatedAt} sont produits par le service.
 */
public record PatientRequest(
        @NotBlank(message = "matricule obligatoire")
        @Size(max = 12, message = "matricule : 12 caractères max")
        @Pattern(regexp = "P-\\d+", message = "matricule attendu au format P-1")
        String matricule,

        @NotBlank(message = "nom obligatoire") @Size(max = 80) String nom,

        @NotBlank(message = "prénom obligatoire") @Size(max = 80) String prenom,

        @NotNull(message = "date de naissance obligatoire")
        @Past(message = "la date de naissance doit être passée")
        LocalDate dateNaissance,

        @Size(max = 20) String telephone,

        @NotBlank(message = "courriel obligatoire")
        @Email(message = "courriel invalide") String courriel,

        StatutPatient statut
) {
    public StatutPatient statutOuDefaut() {
        return statut == null ? StatutPatient.ACTIF : statut;
    }
}
