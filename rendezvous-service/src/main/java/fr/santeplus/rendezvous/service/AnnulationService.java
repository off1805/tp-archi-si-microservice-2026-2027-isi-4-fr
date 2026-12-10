package fr.santeplus.rendezvous.service;

import fr.santeplus.rendezvous.client.ClientsService;
import fr.santeplus.rendezvous.client.dto.CreneauDto;
import fr.santeplus.rendezvous.client.dto.PatientDto;
import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;
import fr.santeplus.rendezvous.messaging.RendezVousEvent;
import fr.santeplus.rendezvous.repo.RendezVousRepository;
import fr.santeplus.rendezvous.web.BusinessException;
import fr.santeplus.rendezvous.web.dto.RendezVousResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Annulation d'un rendez-vous — {@code DELETE /api/rendez-vous/{id}} (dossier §4.3).
 *
 * <p>Le rendez-vous passe à {@code ANNULE}, {@code creneau_actif} redevient {@code NULL} :
 * l'index unique ne s'applique plus et le créneau redevient réservable (scénario B).
 * Le changement d'état passe par {@code @Version} (verrou optimiste, §4.1).</p>
 */
@Service
public class AnnulationService {

    private final RendezVousRepository repository;
    private final ClientsService clients;
    private final ApplicationEventPublisher eventPublisher;

    public AnnulationService(RendezVousRepository repository,
                             ClientsService clients,
                             ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.clients = clients;
        this.eventPublisher = eventPublisher;
    }

    /** {@code 404} si inconnu, {@code 409} si déjà annulé, sinon annulation + événement après commit. */
    @Transactional
    public RendezVousResponse annuler(Long id) {
        RendezVous rdv = repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Rendez-vous " + id + " introuvable"));

        if (rdv.getStatut() == StatutRendezVous.ANNULE) {
            throw BusinessException.conflict("Rendez-vous " + id + " déjà annulé");
        }

        rdv.setStatut(StatutRendezVous.ANNULE);
        rdv.setDateAnnulation(Instant.now());
        rdv.setCreneauActif(null); // libère le créneau : ré-activation possible (§4.3)
        repository.saveAndFlush(rdv);

        // Miroir de confort : le créneau redevient LIBRE (best effort, jamais bloquant)
        clients.majStatutCreneau(rdv.getCreneauId(), "LIBRE");

        // Données de l'événement : rechargées best effort — une panne amont
        // n'empêche jamais une annulation
        PatientDto patient = clients.patientSiAccessible(rdv.getPatientId()).orElse(null);
        CreneauDto creneau = clients.creneauSiAccessible(rdv.getCreneauId()).orElse(null);

        eventPublisher.publishEvent(
                RendezVousEvent.creer(RendezVousEvent.TYPE_ANNULE, rdv, patient, creneau));

        return RendezVousResponse.de(rdv, patient, creneau);
    }
}
