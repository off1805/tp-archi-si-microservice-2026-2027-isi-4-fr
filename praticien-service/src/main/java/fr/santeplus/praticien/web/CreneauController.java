package fr.santeplus.praticien.web;

import fr.santeplus.praticien.domain.StatutCreneau;
import fr.santeplus.praticien.service.CreneauService;
import fr.santeplus.praticien.web.dto.CreneauResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrat REST transversal des créneaux (dossier de conception §2.3).
 * {@code GET /api/creneaux/{id}} est consommé par Rendez-vous : la réponse
 * imbrique toujours le résumé du praticien.
 */
@RestController
@RequestMapping("/api/creneaux")
public class CreneauController {

    private final CreneauService service;

    public CreneauController(CreneauService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public CreneauResponse charger(@PathVariable Long id) {
        return service.charger(id);
    }

    @GetMapping
    public List<CreneauResponse> lister(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depuis,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jusquau,
            @RequestParam(required = false) StatutCreneau statut) {
        return service.lister(depuis, jusquau, statut);
    }

    /** Miroir de l'état de réservation poussé par Rendez-vous (meilleur effort, §2.2). */
    @PatchMapping("/{id}/statut")
    public CreneauResponse changerStatut(@PathVariable Long id, @RequestParam StatutCreneau statut) {
        return service.changerStatut(id, statut);
    }
}
