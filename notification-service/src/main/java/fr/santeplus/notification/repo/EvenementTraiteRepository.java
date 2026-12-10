package fr.santeplus.notification.repo;

import fr.santeplus.notification.domain.EvenementTraite;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Idempotence des événements : {@code existsById(eventId)} indique si un événement
 * a déjà été traité (dossier de conception §4.2).
 */
public interface EvenementTraiteRepository extends JpaRepository<EvenementTraite, String> {
}
