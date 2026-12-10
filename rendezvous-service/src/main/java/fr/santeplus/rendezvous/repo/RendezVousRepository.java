package fr.santeplus.rendezvous.repo;

import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RendezVousRepository extends JpaRepository<RendezVous, Long> {

    /** Vérification applicatif « en deux temps » (dossier §4.1) avant insertion. */
    boolean existsByCreneauActif(Long creneauActif);

    /** Dernier rendez-vous (confirmé ou annulé) attaché à un créneau. */
    Optional<RendezVous> findFirstByCreneauIdOrderByDateReservationDesc(Long creneauId);

    List<RendezVous> findByPatientIdOrderByDateReservationDesc(Long patientId);

    List<RendezVous> findByPatientIdAndStatutOrderByDateReservationDesc(Long patientId, StatutRendezVous statut);

    List<RendezVous> findByStatutOrderByDateReservationDesc(StatutRendezVous statut);

    long countByPatientId(Long patientId);

    long countByPatientIdAndStatut(Long patientId, StatutRendezVous statut);

    long countByStatut(StatutRendezVous statut);
}
