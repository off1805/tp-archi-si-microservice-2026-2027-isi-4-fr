package fr.santeplus.composite.client;

import fr.santeplus.composite.model.PraticienDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Accès aux fiches praticien (praticien-service :8082). */
@FeignClient(name = "praticien-service", contextId = "praticienClient")
public interface PraticienClient {

    /** GET /api/praticiens/{id} — fiche du praticien (404 si inconnu). */
    @GetMapping("/api/praticiens/{id}")
    PraticienDto charger(@PathVariable("id") Long id);
}
