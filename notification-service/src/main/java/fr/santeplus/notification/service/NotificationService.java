package fr.santeplus.notification.service;

import fr.santeplus.notification.domain.EvenementTraite;
import fr.santeplus.notification.event.RendezVousEvent;
import fr.santeplus.notification.repo.EvenementTraiteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestration du traitement d'un événement rendez-vous (dossier de conception §4.3) :
 *
 * <ol>
 *   <li><b>Idempotence</b> — si {@code eventId} figure déjà dans {@code evenement_traite},
 *       le doublon est ignoré sans rien envoyer (scénario de démonstration C) ;</li>
 *   <li>sinon l'événement est marqué traité, puis le courriel simulé et le push FCM
 *       sont émis ;</li>
 *   <li>toute exception remonte au listener → le message n'est pas accusé et le
 *       conteneur le rejoue ; après épuisement des tentatives il part en DLQ.</li>
 * </ol>
 *
 * <p>Le traitement complet est transactionnel : si l'envoi échoue, la marque
 * d'idempotence est annulée (rollback) et le rejeu retentera réellement l'envoi.</p>
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final EvenementTraiteRepository evenementTraiteRepository;
    private final EmailSimuleSender emailSimuleSender;
    private final FcmPushSender fcmPushSender;

    public NotificationService(EvenementTraiteRepository evenementTraiteRepository,
                               EmailSimuleSender emailSimuleSender,
                               FcmPushSender fcmPushSender) {
        this.evenementTraiteRepository = evenementTraiteRepository;
        this.emailSimuleSender = emailSimuleSender;
        this.fcmPushSender = fcmPushSender;
    }

    /**
     * Traite un événement de façon idempotente.
     *
     * @throws RuntimeException toute erreur d'envoi est propagée au listener
     *                         afin de déclencher le rejeu RabbitMQ
     */
    @Transactional
    public void traiter(RendezVousEvent event) {
        if (event == null || event.eventId() == null || event.eventId().isBlank()) {
            // Poison message : sans clé d'idempotence pas de traitement sûr → rejeu → DLQ.
            throw new IllegalArgumentException("Événement sans eventId : clé d'idempotence manquante");
        }

        if (evenementTraiteRepository.existsById(event.eventId())) {
            log.info("doublon ignoré : eventId={} déjà traité (aucun envoi)", event.eventId());
            return;
        }

        // 1. marque l'événement comme traité (transaction englobante : rollback si échec d'envoi)
        evenementTraiteRepository.save(new EvenementTraite(event.eventId()));

        // 2. courriel simulé + push FCM
        emailSimuleSender.envoyer(event);
        fcmPushSender.pousser(event);
    }
}
