package fr.santeplus.composite.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Entrée de rendez-vous agrégée pour le tableau de bord (dossier de conception §5.2) :
 * {@code {reference, statut, creneau:{date,heure}, praticien:{nom,prenom,specialite,siteConsultation}}}.
 * Les blocs {@code creneau} et {@code praticien} sont {@code null} en cas de dégradation
 * de la source praticien-service (la réponse reste partielle mais valide).
 */
public record EntreeRendezVous(
        String reference,
        String statut,
        CreneauResume creneau,
        PraticienResume praticien) {

    /** Résumé du créneau : date + heure uniquement. */
    public record CreneauResume(LocalDate date, LocalTime heure) {
    }

    /** Résumé du praticien : identité + spécialité + site de consultation. */
    public record PraticienResume(String nom, String prenom, String specialite, String siteConsultation) {
    }
}
