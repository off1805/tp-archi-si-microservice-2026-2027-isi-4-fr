package fr.santeplus.rendezvous.client;

import fr.santeplus.rendezvous.client.dto.CreneauDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Accès REST au service Praticiens (dossier de conception §3.1).
 * Résolution par Eureka : {@code lb://PRATICIEN-SVC}.
 */
@FeignClient(name = "praticien-service", path = "/api/creneaux")
public interface CreneauClient {

    /** Créneau — {@code 404} si l'id est inconnu. */
    @GetMapping("/{id}")
    CreneauDto getById(@PathVariable("id") long id);

    /**
     * Miroir de confort : positionne {@code creneau.statut} (LIBRE / RESERVE).
     * Ce champ n'est jamais la source de vérité de la réservation (§2.2).
     */
    @PatchMapping("/{id}/statut")
    void majStatut(@PathVariable("id") long id, @RequestParam("statut") String statut);
}
