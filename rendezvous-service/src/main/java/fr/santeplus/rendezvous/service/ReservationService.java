package fr.santeplus.rendezvous.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;

import fr.santeplus.rendezvous.client.ClientsService;
import fr.santeplus.rendezvous.client.dto.CreneauDto;
import fr.santeplus.rendezvous.client.dto.PatientDto;
import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;
import fr.santeplus.rendezvous.messaging.RendezVousEvent;
import fr.santeplus.rendezvous.repo.RendezVousRepository;
import fr.santeplus.rendezvous.web.BusinessException;
import fr.santeplus.rendezvous.web.dto.RendezVousRequest;
import fr.santeplus.rendezvous.web.dto.RendezVousResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Réservation d'un créneau — {@code POST /api/rendez-vous} (dossier §3.3).
 *
 * <p><b>Garantie 409 (§3.4)</b>, cumul de trois verrous :</p>
 * <ol>
 *   <li>miroir {@code creneau.statut == RESERVE} → 409 ;</li>
 *   <li>contrôle applicatif {@code existsByCreneauActif} avant insertion ;</li>
 *   <li>index {@code UNIQUE (creneau_actif)} en base — un {@link DataIntegrityViolationException}
 *       levé par la base (valable sur N instances) est traduit en HTTP 409.</li>
 * </ol>
 */
@Service
public class ReservationService {

    private final RendezVousRepository repository;
    private final ClientsService clients;
    private final ApplicationEventPublisher eventPublisher;
    private final JdbcTemplate jdbc;

    /**
     * Requête de lecture de la séquence partagée {@code seq_rdv_reference} (créée par
     * {@code data.sql}) : la syntaxe dépend du SGBD (H2 en local, PostgreSQL sous Docker).
     */
    @Value("${rendezvous.sql.prochaine-reference:SELECT NEXT VALUE FOR seq_rdv_reference}")
    private String sqlProchaineReference;

    public ReservationService(RendezVousRepository repository,
                              ClientsService clients,
                              ApplicationEventPublisher eventPublisher,
                              JdbcTemplate jdbc) {
        this.repository = repository;
        this.clients = clients;
        this.eventPublisher = eventPublisher;
        this.jdbc = jdbc;
    }

    /**
     * Étapes du séquence diagram §3.3 : contrôle Patients → contrôle Praticiens →
     * INSERT protégé → miroir best effort → événement APRÈS COMMIT.
     */
    @Transactional
    public RendezVousResponse reserver(RendezVousRequest req) {
        // 1. Le patient doit exister (404) et être ACTIF (422)
        PatientDto patient = clients.patientRequis(req.patientId());
        if (!"ACTIF".equalsIgnoreCase(patient.statut())) {
            throw BusinessException.unprocessable("Le patient est inactif");
        }

        // 2. Le créneau doit exister (404) et être libre — 409 si déjà réservé (miroir)
        CreneauDto creneau = clients.creneauRequis(req.creneauId());
        if ("RESERVE".equalsIgnoreCase(creneau.statut())) {
            throw BusinessException.conflict("Le créneau " + req.creneauId() + " est déjà réservé");
        }
        if (creneau.praticien() == null || creneau.praticien().id() == null) {
            throw BusinessException.serviceUnavailable("service indisponible");
        }

        // 3. Contrôle en deux temps puis INSERT — l'index UNIQUE(creneau_actif) arbitre
        //    la course éventuelle entre instances et lève DataIntegrityViolationException.
        if (repository.existsByCreneauActif(req.creneauId())) {
            throw BusinessException.conflict("Le créneau " + req.creneauId() + " est déjà réservé");
        }

        RendezVous rdv = new RendezVous();
        rdv.setReference(prochaineReference());
        rdv.setPatientId(patient.id());
        rdv.setCreneauId(creneau.id());
        rdv.setPraticienId(creneau.praticien().id());
        rdv.setMotif(req.motif());
        rdv.setStatut(StatutRendezVous.CONFIRME);
        rdv.setDateReservation(Instant.now());
        rdv.setCreneauActif(creneau.id()); // verrou : NULL uniquement si ANNULE

        try {
            repository.saveAndFlush(rdv);
        } catch (DataIntegrityViolationException e) {
            // Course multi-instances : la base a refusé la seconde réservation du créneau.
            throw BusinessException.conflict("Le créneau " + req.creneauId() + " est déjà réservé");
        }

        // 4. Miroir de confort creneau.statut (best effort — jamais bloquant)
        clients.majStatutCreneau(creneau.id(), "RESERVE");

        // 5. Événement publié via AFTER_COMMIT : seulement si la transaction valide
        eventPublisher.publishEvent(
                RendezVousEvent.creer(RendezVousEvent.TYPE_CONFIRME, rdv, patient, creneau));

        return RendezVousResponse.de(rdv, patient, creneau);
    }

    /** Référence {@code RDV-AAAA-NNNN} tirée d'une séquence partagée en base. */
    private String prochaineReference() {
        Long numero = jdbc.queryForObject(sqlProchaineReference, Long.class);
        return String.format("RDV-%d-%04d", LocalDate.now().getYear(), numero);
    }
}
