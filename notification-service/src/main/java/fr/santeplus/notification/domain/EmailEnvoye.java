package fr.santeplus.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Courriel simulé réellement émis (dossier de conception §4.3) : journal consultable
 * via {@code GET /api/notifications/journal}. Aucune donnée réelle n'est envoyée.
 */
@Entity
@Table(name = "email_envoye")
public class EmailEnvoye {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Adresse du patient destinataire. */
    @Column(name = "destinataire", nullable = false, length = 120)
    private String destinataire;

    /** Objet du message. */
    @Column(nullable = false, length = 200)
    private String sujet;

    /** Corps du message (français). */
    @Column(nullable = false, length = 4000)
    private String corps;

    /** Type d'événement à l'origine de l'envoi (RENDEZ_VOUS_CONFIRME / RENDEZ_VOUS_ANNULE). */
    @Column(name = "type_event", nullable = false, length = 40)
    private String typeEvent;

    /** Horodatage de l'envoi simulé. */
    @Column(name = "envoye_le", nullable = false)
    private Instant envoyeLe;

    /** JPA. */
    protected EmailEnvoye() {
    }

    public EmailEnvoye(String destinataire, String sujet, String corps, String typeEvent) {
        this.destinataire = destinataire;
        this.sujet = sujet;
        this.corps = corps;
        this.typeEvent = typeEvent;
        this.envoyeLe = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getDestinataire() {
        return destinataire;
    }

    public String getSujet() {
        return sujet;
    }

    public String getCorps() {
        return corps;
    }

    public String getTypeEvent() {
        return typeEvent;
    }

    public Instant getEnvoyeLe() {
        return envoyeLe;
    }
}
