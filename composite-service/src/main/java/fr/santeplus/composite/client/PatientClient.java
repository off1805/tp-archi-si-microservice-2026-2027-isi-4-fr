package fr.santeplus.composite.client;

import fr.santeplus.composite.model.PatientDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Accès à la fiche patient (patient-service :8081).
 * 404 amont → {@code FeignException.NotFound} (reconverti en enveloppe 404 locale).
 */
@FeignClient(name = "patient-service", contextId = "patientClient")
public interface PatientClient {

    /** GET /api/patients/{id} — fiche complète du patient. */
    @GetMapping("/api/patients/{id}")
    PatientDto charger(@PathVariable("id") Long id);
}
