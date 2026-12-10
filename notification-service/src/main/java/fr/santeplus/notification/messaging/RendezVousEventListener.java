package fr.santeplus.notification.messaging;

import fr.santeplus.notification.config.RabbitConfig;
import fr.santeplus.notification.event.RendezVousEvent;
import fr.santeplus.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consommateur des événements rendez-vous (dossier de conception §4.1).
 *
 * <p>File {@code notification.rendez-vous} — acknowledge AUTO, prefetch 10
 * (configurés dans {@code application.yml}). Le payload JSON est converti vers le record
 * {@link RendezVousEvent} par le {@code Jackson2JsonMessageConverter} de
 * {@link RabbitConfig}.</p>
 *
 * <p>Toute exception propagée depuis {@link NotificationService#traiter} n'aboutit
 * pas à l'accusé de réception : le conteneur rejoue le message (retry, 5 tentatives),
 * puis le rejette sans rejeu — la file le dead-letter alors vers
 * {@code notification.rendez-vous.dlq} via le DLX {@code rendezvous.dlx}.</p>
 */
@Component
public class RendezVousEventListener {

    private static final Logger log = LoggerFactory.getLogger(RendezVousEventListener.class);

    private final NotificationService notificationService;

    public RendezVousEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** Traite un événement de façon idempotente (doublon → aucun envoi). */
    @RabbitListener(queues = RabbitConfig.QUEUE_RENDEZ_VOUS)
    public void onRendezVousEvenement(RendezVousEvent event) {
        log.debug("Événement reçu : eventId={} type={} reference={}",
                event.eventId(), event.type(), event.reference());
        notificationService.traiter(event);
    }
}
