package fr.santeplus.patient;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice Patients — propriétaire exclusif de la base {@code patients_db}.
 * Expose les fiches administratives des patients (CRUD + statut actif/inactif).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class PatientApplication {

    public static void main(String[] args) {
        SpringApplication.run(PatientApplication.class, args);
    }
}
