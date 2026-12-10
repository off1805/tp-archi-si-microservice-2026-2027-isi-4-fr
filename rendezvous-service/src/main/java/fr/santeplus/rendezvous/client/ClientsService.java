package fr.santeplus.rendezvous.client;

import feign.FeignException;
import fr.santeplus.rendezvous.client.dto.CreneauDto;
import fr.santeplus.rendezvous.client.dto.PatientDto;
import fr.santeplus.rendezvous.web.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Passerelle vers les services amont : traduit les erreurs Feign en enveloppe métier
 * (dossier de conception §7) et factorise les appels « best effort » (miroir de statut,
 * rechargement pour l'événement) qui ne doivent jamais faire échouer une opération.
 */
@Component
public class ClientsService {

    private static final Logger log = LoggerFactory.getLogger(ClientsService.class);

    private final PatientClient patientClient;
    private final CreneauClient creneauClient;

    public ClientsService(PatientClient patientClient, CreneauClient creneauClient) {
        this.patientClient = patientClient;
        this.creneauClient = creneauClient;
    }

    /**
     * Fiche patient obligatoire : {@code 404} si absent, {@code 503} si
     * {@code patient-service} est injoignable (panne de l'amont).
     */
    public PatientDto patientRequis(long id) {
        try {
            return patientClient.getById(id);
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw BusinessException.notFound("Patient " + id + " introuvable");
            }
            log.warn("patient-service inaccessible pour le patient {} : {}", id, e.getMessage());
            throw BusinessException.serviceUnavailable("service indisponible");
        } catch (RuntimeException e) {
            log.warn("patient-service injoignable pour le patient {} : {}", id, e.getMessage());
            throw BusinessException.serviceUnavailable("service indisponible");
        }
    }

    /**
     * Créneau obligatoire : {@code 404} si absent, {@code 503} si
     * {@code praticien-service} est injoignable.
     */
    public CreneauDto creneauRequis(long id) {
        try {
            return creneauClient.getById(id);
        } catch (FeignException e) {
            if (e.status() == 404) {
                throw BusinessException.notFound("Créneau " + id + " introuvable");
            }
            log.warn("praticien-service inaccessible pour le créneau {} : {}", id, e.getMessage());
            throw BusinessException.serviceUnavailable("service indisponible");
        } catch (RuntimeException e) {
            log.warn("praticien-service injoignable pour le créneau {} : {}", id, e.getMessage());
            throw BusinessException.serviceUnavailable("service indisponible");
        }
    }

    /** Rechargement best effort pour l'événement d'annulation : jamais bloquant. */
    public Optional<PatientDto> patientSiAccessible(long id) {
        try {
            return Optional.ofNullable(patientClient.getById(id));
        } catch (RuntimeException e) {
            log.warn("Patient {} non rechargé pour l'événement : {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    /** Rechargement best effort pour l'événement d'annulation : jamais bloquant. */
    public Optional<CreneauDto> creneauSiAccessible(long id) {
        try {
            return Optional.ofNullable(creneauClient.getById(id));
        } catch (RuntimeException e) {
            log.warn("Créneau {} non rechargé pour l'événement : {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Miroir de confort {@code creneau.statut} (§2.2) : en cas d'échec on journalise
     * un avertissement — la réservation / l'annulation reste acquise.
     */
    public void majStatutCreneau(long creneauId, String statut) {
        try {
            creneauClient.majStatut(creneauId, statut);
        } catch (RuntimeException e) {
            log.warn("Miroir créneau {} → {} non appliqué : {}", creneauId, statut, e.getMessage());
        }
    }

}
