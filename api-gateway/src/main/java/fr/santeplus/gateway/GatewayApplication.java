package fr.santeplus.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Passerelle API — point d'entrée unique des clients (dossier de conception §6).
 * Assure le routage vers les microservices via Eureka, l'authentification,
 * l'isolation du patient et le quota sur la réservation.
 * Aucune interface n'est servie ici : le client Web (Angular) est un conteneur séparé.
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
