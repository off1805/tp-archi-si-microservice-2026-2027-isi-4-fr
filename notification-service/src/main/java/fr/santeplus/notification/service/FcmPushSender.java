package fr.santeplus.notification.service;

import fr.santeplus.notification.event.RendezVousEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/**
 * Push FCM du rendez-vous (dossier de conception §4.1 / §4.3).
 *
 * <p>Deux modes, pilotés par {@code notification.fcm.actif} :</p>
 * <ul>
 *   <li>{@code false} (défaut) — <b>simulation</b> : journalisation structurée
 *       {@code [FCM SIMULÉ] push=… body=…}, aucune requête sortante ; la démonstration
 *       fonctionne donc sans identifiants Firebase ;</li>
 *   <li>{@code true} — <b>appel réel</b> de l'API FCM.</li>
 * </ul>
 *
 * <p><b>Point d'appel FCM HTTP v1</b> (recommandé par Google) — utilisé ici :</p>
 * <pre>
 * POST https://fcm.googleapis.com/v1/projects/{projet-id}/messages:send
 * Authorization: Bearer {cle-api}          &lt;-- jeton OAuth2 porteur
 * Content-Type: application/json
 * { "message": { "token": "{appareil-test}",
 *                "notification": { "title": …, "body": … },
 *                "data": { "reference": …, "type": … } } }
 * </pre>
 *
 * <p><b>Variante legacy</b> (sans projet-id) :</p>
 * <pre>
 * POST https://fcm.googleapis.com/fcm/send
 * Authorization: key={cle-api}
 * </pre>
 *
 * <p>Un échec HTTP est converti en exception → propagée au listener → rejeu
 * RabbitMQ, puis DLQ après épuisement des tentatives (dossier §4.3).</p>
 */
@Component
public class FcmPushSender {

    private static final Logger log = LoggerFactory.getLogger(FcmPushSender.class);

    /** URL de l'API FCM HTTP v1, interpolée avec l'identifiant du projet Firebase. */
    private static final String FCM_V1_URL = "https://fcm.googleapis.com/v1/projects/%s/messages:send";

    /** Activation de l'appel réel (défaut false = simulation). */
    @Value("${notification.fcm.actif:false}")
    private boolean actif;

    /** Jeton OAuth2 de service (API v1). */
    @Value("${notification.fcm.cle-api:}")
    private String cleApi;

    /** Identifiant du projet Firebase. */
    @Value("${notification.fcm.projet-id:}")
    private String projetId;

    /** Jeton d'appareil de test ciblé par le push. */
    @Value("${notification.fcm.appareil-test:}")
    private String appareilTest;

    private final RestClient restClient = RestClient.create();

    /**
     * Émet (ou simule) le push indiquant que le rendez-vous a été mis à jour
     * et invitant le patient à ouvrir son espace.
     */
    public void pousser(RendezVousEvent event) {
        String corps = corpsPousse(event);
        String titre = "SantePlus — rendez-vous " + event.reference();

        if (!actif) {
            log.info("[FCM SIMULÉ] push={} body={}", appareilTest, corps);
            return;
        }

        Map<String, Object> payload = Map.of(
                "message", Map.of(
                        "token", String.valueOf(appareilTest),
                        "notification", Map.of("title", titre, "body", corps),
                        "data", Map.of(
                                "reference", String.valueOf(event.reference()),
                                "type", String.valueOf(event.type()))));

        try {
            restClient.post()
                    .uri(String.format(FCM_V1_URL, projetId))
                    .header("Authorization", "Bearer " + cleApi)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("[FCM ENVOYÉ] push={} reference={}", appareilTest, event.reference());
        } catch (RestClientException e) {
            // Propagée au listener : rejeu RabbitMQ puis DLQ après épuisement des tentatives.
            throw new IllegalStateException(
                    "Échec de l'envoi du push FCM pour le rendez-vous " + event.reference(), e);
        }
    }

    /**
     * Corps du push : annonce la mise à jour du rendez-vous et invite le patient
     * à ouvrir son espace patient (exigence du dossier de conception §4).
     */
    private String corpsPousse(RendezVousEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append("Votre rendez-vous ").append(event.reference());
        if (event.creneau() != null && event.creneau().date() != null) {
            sb.append(" du ").append(event.creneau().date());
            if (event.creneau().heure() != null) {
                sb.append(" à ").append(event.creneau().heure());
            }
        }
        sb.append(" a été mis à jour : ")
                .append(event.estAnnulation() ? "ANNULE" : "CONFIRME")
                .append(". Ouvrez votre espace patient pour plus de détails.");
        return sb.toString();
    }
}
