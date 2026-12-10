package fr.santeplus.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Microservice Notifications — propriétaire exclusif des tables
 * {@code evenement_traite} (idempotence) et {@code email_envoye} (courriels simulés).
 * Consomme les événements rendez-vous publiés sur l'exchange topic {@code rendezvous.events}
 * et simule l'envoi de courriels + de push FCM (dossier de conception §4).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class NotificationApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}
