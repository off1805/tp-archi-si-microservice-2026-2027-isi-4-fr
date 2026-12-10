package fr.santeplus.composite;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Microservice Composite — service d'agrégation en lecture du tableau de bord
 * patient (dossier de conception §5). Aucune base propre : DataSource et JPA sont
 * explicitement exclus pour garantir l'absence totale de stockage.
 * Les données proviennent exclusivement de patient-service, praticien-service
 * et rendezvous-service via Feign (résolution Eureka + équilibrage de charge).
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
@EnableDiscoveryClient
@EnableFeignClients
public class CompositeApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompositeApplication.class, args);
    }
}
