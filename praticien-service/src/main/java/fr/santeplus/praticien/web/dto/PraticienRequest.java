package fr.santeplus.praticien.web.dto;

import fr.santeplus.praticien.domain.StatutPraticien;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Corps d'une création / mise à jour de fiche praticien.
 * Les champs {@code id}, {@code createdAt} et {@code updatedAt} sont produits par le service.
 */
public record PraticienRequest(
        @NotBlank(message = "matricule obligatoire")
        @Size(max = 12, message = "matricule : 12 caractères max")
        @Pattern(regexp = "PR-\\d+", message = "matricule attendu au format PR-1")
        String matricule,

        @NotBlank(message = "nom obligatoire") @Size(max = 80) String nom,

        @NotBlank(message = "prénom obligatoire") @Size(max = 80) String prenom,

        @NotBlank(message = "spécialité obligatoire") @Size(max = 60) String specialite,

        @NotBlank(message = "site de consultation obligatoire") @Size(max = 80) String siteConsultation,

        @NotBlank(message = "courriel obligatoire")
        @Email(message = "courriel invalide") String courriel,

        @Size(max = 20) String telephone,

        StatutPraticien statut
) {
    public StatutPraticien statutOuDefaut() {
        return statut == null ? StatutPraticien.ACTIF : statut;
    }
}
