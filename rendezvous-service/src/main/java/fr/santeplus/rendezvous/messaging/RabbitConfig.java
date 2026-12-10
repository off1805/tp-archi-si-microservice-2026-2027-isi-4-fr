package fr.santeplus.rendezvous.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Infrastructure RabbitMQ du service Rendez-vous (dossier §4.2) :
 * exchange topic durable {@code rendezvous.events} + conversion JSON
 * ({@code content-type: application/json}).
 */
@Configuration
public class RabbitConfig {

    /** Exchange topic durable — partagé avec notification-service. */
    public static final String EXCHANGE_RENDEZVOUS = "rendezvous.events";

    @Bean
    public TopicExchange rendezVousEventsExchange() {
        // durable = true, autoDelete = false : les messages survivent à un redémarrage (scénario C)
        return new TopicExchange(EXCHANGE_RENDEZVOUS, true, false);
    }

    /** Serialise les événements en JSON (Jackson + dates ISO, cf. application.yml). */
    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
