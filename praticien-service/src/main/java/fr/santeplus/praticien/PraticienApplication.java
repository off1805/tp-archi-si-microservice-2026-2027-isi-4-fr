package fr.santeplus.praticien;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice Praticiens — propriétaire exclusif de la base {@code praticiens_db}.
 * Expose les fiches professionnelles des praticiens et leurs créneaux de consultation.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class PraticienApplication {

    public static void main(String[] args) {
        SpringApplication.run(PraticienApplication.class, args);
    }
}
