package fr.santeplus.rendezvous.client;

import fr.santeplus.rendezvous.client.dto.PatientDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Accès REST au service Patients (dossier de conception §3.1).
 * Résolution par Eureka : {@code lb://PATIENT-SVC}.
 */
@FeignClient(name = "patient-service", path = "/api/patients")
public interface PatientClient {

    /** Fiche du patient — {@code 404} si l'id est inconnu. */
    @GetMapping("/{id}")
    PatientDto getById(@PathVariable("id") long id);
}
