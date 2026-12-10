package fr.santeplus.praticien.web.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import fr.santeplus.praticien.domain.Creneau;
import fr.santeplus.praticien.domain.Praticien;
import fr.santeplus.praticien.domain.StatutCreneau;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Réponse créneau : le praticien est toujours imbriqué (résumé),
 * jamais exposé sous forme d'entité technique (contrat §2.3).
 */
public record CreneauResponse(
        Long id,
        LocalDate date,
        @JsonFormat(pattern = "HH:mm") LocalTime heure,
        int dureeMin,
        StatutCreneau statut,
        PraticienResume praticien
) {
    public static CreneauResponse from(Creneau creneau, Praticien praticien) {
        return new CreneauResponse(
                creneau.getId(),
                creneau.getDate(),
                creneau.getHeure(),
                creneau.getDureeMin(),
                creneau.getStatut(),
                new PraticienResume(
                        praticien.getId(),
                        praticien.getMatricule(),
                        praticien.getNom(),
                        praticien.getPrenom(),
                        praticien.getSpecialite(),
                        praticien.getSiteConsultation()
                )
        );
    }
}
