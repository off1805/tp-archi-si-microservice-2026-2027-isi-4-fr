package fr.santeplus.rendezvous;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Microservice Rendez-vous — propriétaire exclusif de la base {@code rendezvous_db}.
 * Seul décideur de l'état de réservation d'un créneau : réservation (409 garanti en base),
 * annulation, historique — plus la publication des événements RabbitMQ (§4.2).
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients
public class RendezVousApplication {

    public static void main(String[] args) {
        SpringApplication.run(RendezVousApplication.class, args);
    }
}
