package fr.santeplus.notification.repo;

import fr.santeplus.notification.domain.EmailEnvoye;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmailEnvoyeRepository extends JpaRepository<EmailEnvoye, Long> {

    /** Les 50 derniers courriels simulés, du plus récent au plus ancien (journal de démo). */
    List<EmailEnvoye> findTop50ByOrderByEnvoyeLeDesc();
}
