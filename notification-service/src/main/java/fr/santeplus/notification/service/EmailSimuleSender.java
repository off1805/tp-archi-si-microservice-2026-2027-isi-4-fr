package fr.santeplus.notification.service;

import fr.santeplus.notification.domain.EmailEnvoye;
import fr.santeplus.notification.event.RendezVousEvent;
import fr.santeplus.notification.repo.EmailEnvoyeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Courriel simulé (dossier de conception §4.1 / §4.3) : le message n'est jamais
 * réellement transporté — il est journalisé avec un tag structuré
 * {@code [EMAIL SIMULÉ] to=… subject=…} et persisté dans la table {@code email_envoye}.
 * Aucune transaction propre : l'écriture rejoint la transaction du traitement
 * d'événement (rollback commun en cas d'échec du push).
 */
@Component
public class EmailSimuleSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSimuleSender.class);

    private final EmailEnvoyeRepository repository;

    /** {@code true} (défaut) = simulation ; {@code false} = SMTP réel non branché → envoi ignoré. */
    @Value("${notification.email.simulateur:true}")
    private boolean simulateur;

    public EmailSimuleSender(EmailEnvoyeRepository repository) {
        this.repository = repository;
    }

    /** Construit, journalise et archive le courriel lié à l'événement. */
    public void envoyer(RendezVousEvent event) {
        if (!simulateur) {
            log.info("SMTP non branché — envoi réel ignoré pour eventId={}", event.eventId());
            return;
        }

        String destinataire = event.patient() == null ? null : event.patient().courriel();
        String sujet = sujet(event);
        String corps = corps(event);

        repository.save(new EmailEnvoye(destinataire, sujet, corps, event.type()));
        log.info("[EMAIL SIMULÉ] to={} subject={}", destinataire, sujet);
    }

    /**
     * Objet du message : «Votre rendez-vous RDV-2026-XXXX est confirmé / est annulé».
     */
    private String sujet(RendezVousEvent event) {
        String reference = event.reference();
        return event.estAnnulation()
                ? "Votre rendez-vous " + reference + " est annulé"
                : "Votre rendez-vous " + reference + " est confirmé";
    }

    /**
     * Corps en français : mentionne la date et l'heure du créneau, le praticien
     * et invite le patient à ouvrir son espace (exigence du dossier §4).
     */
    private String corps(RendezVousEvent event) {
        StringBuilder sb = new StringBuilder();

        String nomComplet = "";
        if (event.patient() != null) {
            nomComplet = trim(event.patient().prenom()) + " " + trim(event.patient().nom());
        }
        sb.append("Bonjour ").append(nomComplet.trim()).append(",\n\n");

        sb.append("Votre rendez-vous ").append(event.reference())
                .append(event.estAnnulation() ? " est annulé." : " est confirmé.")
                .append("\n\n");

        if (event.creneau() != null && event.creneau().date() != null) {
            sb.append("Créneau : le ").append(event.creneau().date());
            if (event.creneau().heure() != null) {
                sb.append(" à ").append(event.creneau().heure());
            }
            sb.append('\n');
        }
        if (event.praticien() != null) {
            sb.append("Praticien : ").append(trim(event.praticien().prenom())).append(' ')
                    .append(trim(event.praticien().nom()));
            if (event.praticien().specialite() != null) {
                sb.append(" (").append(event.praticien().specialite()).append(')');
            }
            if (event.praticien().siteConsultation() != null) {
                sb.append(" — site de consultation ").append(event.praticien().siteConsultation());
            }
            sb.append('\n');
        }
        if (event.motif() != null && !event.motif().isBlank()) {
            sb.append("Motif : ").append(event.motif()).append('\n');
        }

        sb.append("\nOuvrez votre espace patient pour plus de détails.\n\n");
        sb.append("— L'équipe SantePlus");
        return sb.toString();
    }

    private String trim(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }
}
