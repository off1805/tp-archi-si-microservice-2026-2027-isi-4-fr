package fr.santeplus.notification.web;

import fr.santeplus.notification.domain.EmailEnvoye;
import fr.santeplus.notification.repo.EmailEnvoyeRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Points d'accès du service Notifications (aide à la démonstration) :
 * journal des courriels simulés envoyés.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final EmailEnvoyeRepository repository;

    public NotificationController(EmailEnvoyeRepository repository) {
        this.repository = repository;
    }

    /** Les 50 derniers courriels simulés, du plus récent au plus ancien. */
    @GetMapping("/journal")
    public List<EmailEnvoye> journal() {
        return repository.findTop50ByOrderByEnvoyeLeDesc();
    }
}
