package fr.santeplus.praticien.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Créneau de consultation d'un praticien.
 * Le lien {@code praticien_id} est une clé logique (pas de FK inter-services),
 * l'unicité métier est {@code UNIQUE(date, heure, praticien_id)} (§2.2).
 */
@Entity
@Table(
    name = "creneau",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_creneau", columnNames = {"date", "heure", "praticien_id"})
    }
)
public class Creneau {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private LocalTime heure;

    @Column(name = "duree_min")
    private int dureeMin = 30;

    @Column(name = "praticien_id", nullable = false)
    private Long praticienId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutCreneau statut = StatutCreneau.LIBRE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    // --- Getters / Setters -------------------------------------------------

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public LocalTime getHeure() { return heure; }
    public void setHeure(LocalTime heure) { this.heure = heure; }

    public int getDureeMin() { return dureeMin; }
    public void setDureeMin(int dureeMin) { this.dureeMin = dureeMin; }

    public Long getPraticienId() { return praticienId; }
    public void setPraticienId(Long praticienId) { this.praticienId = praticienId; }

    public StatutCreneau getStatut() { return statut; }
    public void setStatut(StatutCreneau statut) { this.statut = statut; }

    public Instant getCreatedAt() { return createdAt; }
}
