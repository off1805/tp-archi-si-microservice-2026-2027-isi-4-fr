package fr.santeplus.composite.client;

import fr.santeplus.composite.model.RendezVousDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Accès à la liste des rendez-vous d'un patient (rendezvous-service :8083).
 * Les filtres période ({@code du}/{@code au}) et statut sont transmis tels quels.
 *
 * <p>Les dates sont transmises sous forme de {@code String} au format ISO
 * {@code yyyy-MM-dd} : Feign sérialiserait un {@link java.time.LocalDate} selon
 * la locale de la JVM (ex. {@code dd/MM/yyyy}), que rendezvous-service rejette
 * en 400 — il parse en ISO.</p>
 */
@FeignClient(name = "rendezvous-service", contextId = "rendezVousClient")
public interface RendezVousClient {

    /** GET /api/rendez-vous?patientId=&statut=&du=&au= — tous les paramètres sont optionnels (dates ISO). */
    @GetMapping("/api/rendez-vous")
    List<RendezVousDto> lister(@RequestParam(value = "patientId", required = false) Long patientId,
                               @RequestParam(value = "statut", required = false) String statut,
                               @RequestParam(value = "du", required = false) String du,
                               @RequestParam(value = "au", required = false) String au);
}
