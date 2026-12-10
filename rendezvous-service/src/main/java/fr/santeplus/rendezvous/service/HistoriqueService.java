package fr.santeplus.rendezvous.service;

import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;
import fr.santeplus.rendezvous.repo.RendezVousRepository;
import fr.santeplus.rendezvous.web.BusinessException;
import fr.santeplus.rendezvous.web.dto.StatistiquesRendezVous;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Consultation historique — {@code GET /api/rendez-vous…} (dossier §3.3).
 * Lecture seule : filtres période ({@code du}/{@code au} sur {@code date_reservation}),
 * statut, patient, plus les agrégats du tableau de bord.
 */
@Service
public class HistoriqueService {

    private final RendezVousRepository repository;

    public HistoriqueService(RendezVousRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public RendezVous charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Rendez-vous " + id + " introuvable"));
    }

    /**
     * Liste filtrée. Le filtrage DB porte sur les dimensions indexées
     * ({@code patient_id, statut}) ; la période est affinée sur les bornes
     * {@code du} (inclus) / {@code au} (jour entier inclus).
     */
    @Transactional(readOnly = true)
    public List<RendezVous> lister(Long patientId, StatutRendezVous statut, LocalDate du, LocalDate au) {
        List<RendezVous> resultats;
        if (patientId != null && statut != null) {
            resultats = repository.findByPatientIdAndStatutOrderByDateReservationDesc(patientId, statut);
        } else if (patientId != null) {
            resultats = repository.findByPatientIdOrderByDateReservationDesc(patientId);
        } else if (statut != null) {
            resultats = repository.findByStatutOrderByDateReservationDesc(statut);
        } else {
            resultats = repository.findAll(Sort.by(Sort.Direction.DESC, "dateReservation"));
        }
        if (du == null && au == null) {
            return resultats;
        }
        ZoneId zone = ZoneId.systemDefault();
        Instant debut = du == null ? null : du.atStartOfDay(zone).toInstant();
        Instant fin = au == null ? null : au.plusDays(1).atStartOfDay(zone).toInstant();
        return resultats.stream()
                .filter(r -> debut == null || !r.getDateReservation().isBefore(debut))
                .filter(r -> fin == null || r.getDateReservation().isBefore(fin))
                .toList();
    }

    /** Dernier rendez-vous d'un créneau — {@code 204} s'il n'y en a jamais eu. */
    @Transactional(readOnly = true)
    public Optional<RendezVous> parCreneau(Long creneauId) {
        return repository.findFirstByCreneauIdOrderByDateReservationDesc(creneauId);
    }

    /** Agrégats {@code {total, confirmes, annules}} — par patient ou sur tout le portefeuille. */
    @Transactional(readOnly = true)
    public StatistiquesRendezVous statistiques(Long patientId) {
        if (patientId != null) {
            long total = repository.countByPatientId(patientId);
            long confirmes = repository.countByPatientIdAndStatut(patientId, StatutRendezVous.CONFIRME);
            long annules = repository.countByPatientIdAndStatut(patientId, StatutRendezVous.ANNULE);
            return new StatistiquesRendezVous(total, confirmes, annules);
        }
        long total = repository.count();
        long confirmes = repository.countByStatut(StatutRendezVous.CONFIRME);
        long annules = repository.countByStatut(StatutRendezVous.ANNULE);
        return new StatistiquesRendezVous(total, confirmes, annules);
    }
}
