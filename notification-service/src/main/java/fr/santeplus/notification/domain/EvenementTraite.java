package fr.santeplus.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Trace d'idempotence (dossier de conception §4.2) : une ligne par {@code eventId}
 * d'événement rendez-vous déjà traité. La contrainte {@code event_id PK} interdit
 * tout double courriel, y compris en cas de livraison concurrente du même message.
 */
@Entity
@Table(name = "evenement_traite")
public class EvenementTraite {

    /** UUID de l'événement (clé d'idempotence), 64 caractères max. */
    @Id
    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    /** Horodatage du traitement. */
    @Column(name = "traite_le", nullable = false)
    private Instant traiteLe;

    /** JPA. */
    protected EvenementTraite() {
    }

    public EvenementTraite(String eventId) {
        this.eventId = eventId;
        this.traiteLe = Instant.now();
    }

    public String getEventId() {
        return eventId;
    }

    public Instant getTraiteLe() {
        return traiteLe;
    }
}
