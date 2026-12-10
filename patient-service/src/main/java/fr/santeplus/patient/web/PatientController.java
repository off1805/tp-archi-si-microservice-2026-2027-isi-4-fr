package fr.santeplus.patient.web;

import fr.santeplus.patient.domain.Patient;
import fr.santeplus.patient.domain.StatutPatient;
import fr.santeplus.patient.service.PatientService;
import fr.santeplus.patient.web.dto.PatientRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrat REST du service Patients (dossier de conception §1.3).
 * Consommé directement par Rendez-vous et par le service composite.
 */
@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientService service;
    private final fr.santeplus.patient.repo.PatientRepository repository;

    public PatientController(PatientService service, fr.santeplus.patient.repo.PatientRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<Patient> creer(@Valid @RequestBody PatientRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(req));
    }

    @GetMapping
    public List<Patient> lister(@RequestParam(required = false) StatutPatient statut,
                                @RequestParam(required = false) String q) {
        return service.lister(statut, q);
    }

    @GetMapping("/{id}")
    public Patient charger(@PathVariable Long id) {
        return service.charger(id);
    }

    /**
     * Recherche par courriel — utilisée par la passerelle pour valider
     * l'identité d'un patient lors de la connexion (POST /api/auth/login).
     */
    @GetMapping("/courriel/{courriel}")
    public Patient chargerParCourriel(@PathVariable String courriel) {
        return repository.findByCourrielIgnoreCase(courriel)
                .orElseThrow(() -> BusinessException.notFound("Aucun patient pour le courriel " + courriel));
    }

    @PutMapping("/{id}")
    public Patient modifier(@PathVariable Long id, @Valid @RequestBody PatientRequest req) {
        return service.modifier(id, req);
    }

    @PatchMapping("/{id}/statut")
    public Patient changerStatut(@PathVariable Long id, @RequestParam StatutPatient statut) {
        return service.changerStatut(id, statut);
    }
}
