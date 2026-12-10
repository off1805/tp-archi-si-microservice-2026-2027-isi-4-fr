package fr.santeplus.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologie RabbitMQ du service Notifications (dossier de conception §4.2) :
 *
 * <pre>
 * rendezvous.events (topic, durable)
 *   └── binding rendez-vous.# ──► notification.rendez-vous (file durable)
 *                                      │ rejet définitif (rejeux épuisés)
 * rendezvous.dlx (DLX, durable) ◄──────┘
 *   └── binding # ──► notification.rendez-vous.dlq (file morte durable)
 * </pre>
 */
@Configuration
public class RabbitConfig {

    /** Exchange topic durable émis par le service Rendez-vous. */
    public static final String EXCHANGE_EVENEMENTS = "rendezvous.events";

    /** File durable de consommation. */
    public static final String QUEUE_RENDEZ_VOUS = "notification.rendez-vous";

    /** Pattern de routage des événements rendez-vous (confirme / annule / …). */
    public static final String ROUTING_KEY_RENDEZ_VOUS = "rendez-vous.#";

    /** Dead-letter exchange : reçoit les messages rejetés sans rejeu. */
    public static final String DLX = "rendezvous.dlx";

    /** File morte : destination finale des poison messages (après épuisement des rejeux). */
    public static final String QUEUE_DLQ = "notification.rendez-vous.dlq";

    /** Exchange topic durable, déclaré ici pour garantir son existence à la consommation. */
    @Bean
    public TopicExchange rendezVousEventsExchange() {
        return new TopicExchange(EXCHANGE_EVENEMENTS, true, false);
    }

    /** Dead-letter exchange (DLX) : tout message rejeté depuis la file principale y arrive.
     * Spring AMQP ne fournit pas de classe {@code DeadLetterExchange} : le DLX est un
     * simple exchange durable de type topic (binding {@code #} ci-dessous). */
    @Bean
    public TopicExchange rendezVousDlx() {
        return new TopicExchange(DLX, true, false);
    }

    /**
     * File durable de consommation, reliée au DLX : un message rejeté sans rejeu
     * (rejeux épuisés, conversion impossible) est republié dans {@code rendezvous.dlx}.
     */
    @Bean
    public Queue notificationRendezVousQueue() {
        return QueueBuilder.durable(QUEUE_RENDEZ_VOUS)
                .withArgument("x-dead-letter-exchange", DLX)
                .build();
    }

    /** File morte durable : conserve les messages en échec pour inspection / rejeu manuel. */
    @Bean
    public Queue notificationRendezVousDlq() {
        return QueueBuilder.durable(QUEUE_DLQ).build();
    }

    /** Rattachement de la file principale à l'exchange topic (routing key {@code rendez-vous.#}). */
    @Bean
    public Binding notificationRendezVousBinding(Queue notificationRendezVousQueue,
                                                 TopicExchange rendezVousEventsExchange) {
        return BindingBuilder.bind(notificationRendezVousQueue)
                .to(rendezVousEventsExchange)
                .with(ROUTING_KEY_RENDEZ_VOUS);
    }

    /**
     * Rattachement de la file morte au DLX. Les messages dead-letterés conservent
     * leur routing key d'origine ({@code rendez-vous.confirme}, {@code rendez-vous.annule}) :
     * le pattern {@code #} les capte tous.
     */
    @Bean
    public Binding notificationDlqBinding(Queue notificationRendezVousDlq,
                                          TopicExchange rendezVousDlx) {
        return BindingBuilder.bind(notificationRendezVousDlq)
                .to(rendezVousDlx)
                .with("#");
    }

    /**
     * Convertisseur JSON entrant : le payload publié par rendezvous-service est
     * désérialisé vers le type concrètement inféré de l'argument du {@code @RabbitListener}
     * (précédence par défaut sur l'en-tête {@code __TypeId__}, cf. Spring AMQP
     * {@code AbstractJackson2MessageConverter}), avec prise en charge des dates ISO-8601
     * via {@code JacksonUtils.enhancedObjectMapper()}.
     */
    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
