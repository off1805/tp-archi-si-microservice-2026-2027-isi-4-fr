package fr.santeplus.rendezvous.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publication des événements Rendez-vous sur l'exchange topic {@code rendezvous.events}.
 *
 * <p>La publication est branchée sur {@code AFTER_COMMIT} : le message n'est émis qu'une
 * fois la transaction DB validée — on ne peut pas annoncer un rendez-vous qui n'existe pas
 * (dossier §3.2 « publication après commit »). Si RabbitMQ est indisponible, on journalise
 * un avertissement : la réservation / l'annulation reste acquise (l'asynchrone ne rate pas
 * l'opération synchrone, il la retarde).</p>
 */
@Component
public class RendezVousEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RendezVousEventPublisher.class);

    private static final String ROUTE_CONFIRME = "rendez-vous.confirme";
    private static final String ROUTE_ANNULE = "rendez-vous.annule";

    private final RabbitTemplate rabbitTemplate;

    public RendezVousEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /** Émet l'événement APRÈS COMMIT de la transaction en cours. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publier(RendezVousEvent event) {
        String routingKey = RendezVousEvent.TYPE_ANNULE.equals(event.type())
                ? ROUTE_ANNULE
                : ROUTE_CONFIRME;
        try {
            rabbitTemplate.convertAndSend(
                    RabbitConfig.EXCHANGE_RENDEZVOUS,
                    routingKey,
                    event,
                    message -> {
                        // Message persistant : survit au redémarrage du broker (§3.2)
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        return message;
                    });
            log.info("Événement {} publié sur {} ({})", event.type(), routingKey, event.eventId());
        } catch (Exception e) {
            log.warn("Publication de l'événement {} impossible : {}", event.type(), e.getMessage());
        }
    }
}
