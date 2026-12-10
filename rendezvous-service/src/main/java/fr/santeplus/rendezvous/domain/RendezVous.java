package fr.santeplus.rendezvous.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

/**
 * Rendez-vous — modèle du dossier de conception §3.2.
 * Ce service est le seul décideur de l'état de réservation d'un créneau.
 *
 * <p><b>Garantie 409 multi-instances (§3.4)</b> : la colonne {@code creneau_actif}
 * porte le {@code creneauId} tant que le rendez-vous est {@code CONFIRME}, et {@code NULL}
 * dès qu'il est {@code ANNULE}. La contrainte {@code UNIQUE} sur cette colonne
 * (voir {@code data.sql} et l'attribut {@code unique} du champ) bloque toute seconde
 * réservation confirmée du même créneau <b>au niveau de la base</b>, donc aussi sur
 * plusieurs instances du service, tout en autorisant la ré-annulation / ré-activité
 * : les {@code NULL} sont distincts en SQL.</p>
 */
@Entity
@Table(
    name = "rendez_vous",
    indexes = {
        @Index(name = "ix_rdv_patient_statut", columnList = "patient_id, statut"),
        @Index(name = "ix_rdv_date_reservation", columnList = "date_reservation")
    }
)
public class RendezVous {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Référence lisible au format {@code RDV-2026-0001}, générée depuis une séquence en base. */
    @Column(name = "reference", nullable = false, length = 20, unique = true)
    private String reference;

    /** Id métier Patients — pas de clé étrangère inter-services. */
    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Column(name = "creneau_id", nullable = false)
    private Long creneauId;

    /** Praticien dénormalisé pour l'historique. */
    @Column(name = "praticien_id", nullable = false)
    private Long praticienId;

    @Column(length = 200)
    private String motif;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutRendezVous statut = StatutRendezVous.CONFIRME;

    @Column(name = "date_reservation", nullable = false)
    private Instant dateReservation;

    @Column(name = "date_annulation")
    private Instant dateAnnulation;

    /**
     * Verrou d'intégrité : vaut {@code creneauId} tant que {@code CONFIRME},
     * {@code NULL} quand {@code ANNULE}. UNIQUE → une seule réservation active par créneau.
     */
    @Column(name = "creneau_actif", unique = true)
    private Long creneauActif;

    /** Verrou optimiste pour les changements d'état (annulation). */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    // --- Getters / Setters -------------------------------------------------

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public Long getPatientId() { return patientId; }
    public void setPatientId(Long patientId) { this.patientId = patientId; }

    public Long getCreneauId() { return creneauId; }
    public void setCreneauId(Long creneauId) { this.creneauId = creneauId; }

    public Long getPraticienId() { return praticienId; }
    public void setPraticienId(Long praticienId) { this.praticienId = praticienId; }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    public StatutRendezVous getStatut() { return statut; }
    public void setStatut(StatutRendezVous statut) { this.statut = statut; }

    public Instant getDateReservation() { return dateReservation; }
    public void setDateReservation(Instant dateReservation) { this.dateReservation = dateReservation; }

    public Instant getDateAnnulation() { return dateAnnulation; }
    public void setDateAnnulation(Instant dateAnnulation) { this.dateAnnulation = dateAnnulation; }

    public Long getCreneauActif() { return creneauActif; }
    public void setCreneauActif(Long creneauActif) { this.creneauActif = creneauActif; }

    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
