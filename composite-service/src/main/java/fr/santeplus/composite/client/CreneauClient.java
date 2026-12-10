package fr.santeplus.composite.client;

import fr.santeplus.composite.model.CreneauDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Accès aux créneaux (praticien-service :8082, ressource {@code /api/creneaux}). */
@FeignClient(name = "praticien-service", contextId = "creneauClient")
public interface CreneauClient {

    /** GET /api/creneaux/{id} — créneau horaire (404 si inconnu). */
    @GetMapping("/api/creneaux/{id}")
    CreneauDto charger(@PathVariable("id") Long id);
}
