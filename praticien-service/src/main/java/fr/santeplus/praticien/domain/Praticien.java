package fr.santeplus.praticien.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Fiche professionnelle d'un praticien (données fictives uniquement).
 * Modèle de données du dossier de conception §2.2.
 */
@Entity
@Table(
    name = "praticien",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_praticien_matricule", columnNames = "matricule"),
        @UniqueConstraint(name = "uk_praticien_courriel", columnNames = "courriel")
    }
)
public class Praticien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 12)
    private String matricule;

    @Column(nullable = false, length = 80)
    private String nom;

    @Column(nullable = false, length = 80)
    private String prenom;

    @Column(nullable = false, length = 60)
    private String specialite;

    @Column(name = "site_consultation", nullable = false, length = 80)
    private String siteConsultation;

    @Column(nullable = false, length = 120)
    private String courriel;

    @Column(length = 20)
    private String telephone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatutPraticien statut = StatutPraticien.ACTIF;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    // --- Getters / Setters -------------------------------------------------

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMatricule() { return matricule; }
    public void setMatricule(String matricule) { this.matricule = matricule; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getSpecialite() { return specialite; }
    public void setSpecialite(String specialite) { this.specialite = specialite; }

    public String getSiteConsultation() { return siteConsultation; }
    public void setSiteConsultation(String siteConsultation) { this.siteConsultation = siteConsultation; }

    public String getCourriel() { return courriel; }
    public void setCourriel(String courriel) { this.courriel = courriel; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public StatutPraticien getStatut() { return statut; }
    public void setStatut(StatutPraticien statut) { this.statut = statut; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    /** Renvoie {@code true} si le praticien peut recevoir des patients. */
    public boolean estActif() {
        return statut == StatutPraticien.ACTIF;
    }
}
