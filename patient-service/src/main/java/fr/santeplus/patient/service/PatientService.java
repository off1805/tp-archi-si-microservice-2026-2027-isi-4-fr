package fr.santeplus.patient.service;

import fr.santeplus.patient.domain.Patient;
import fr.santeplus.patient.domain.StatutPatient;
import fr.santeplus.patient.repo.PatientRepository;
import fr.santeplus.patient.web.BusinessException;
import fr.santeplus.patient.web.dto.PatientRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Règles du service Patients : unicité du matricule et du courriel,
 * gestion du statut actif / inactif.
 */
@Service
public class PatientService {

    private final PatientRepository repository;

    public PatientService(PatientRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Patient> lister(StatutPatient statut, String q) {
        if (statut != null && q != null && !q.isBlank()) {
            return repository.findByStatutAndNomContainingIgnoreCase(statut, q.trim());
        }
        if (statut != null) {
            return repository.findByStatut(statut);
        }
        if (q != null && !q.isBlank()) {
            return repository.findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(q.trim(), q.trim());
        }
        return repository.findAll();
    }

    @Transactional(readOnly = true)
    public Patient charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Patient " + id + " introuvable"));
    }

    @Transactional
    public Patient creer(PatientRequest req) {
        if (repository.existsByMatricule(req.matricule())) {
            throw BusinessException.conflict("Matricule " + req.matricule() + " déjà utilisé");
        }
        if (repository.existsByCourrielIgnoreCase(req.courriel())) {
            throw BusinessException.conflict("Courriel " + req.courriel() + " déjà utilisé");
        }
        Patient p = new Patient();
        appliquer(p, req);
        return repository.save(p);
    }

    @Transactional
    public Patient modifier(Long id, PatientRequest req) {
        Patient p = charger(id);
        if (!p.getMatricule().equals(req.matricule())
                && repository.existsByMatricule(req.matricule())) {
            throw BusinessException.conflict("Matricule " + req.matricule() + " déjà utilisé");
        }
        if (!p.getCourriel().equalsIgnoreCase(req.courriel())
                && repository.existsByCourrielIgnoreCase(req.courriel())) {
            throw BusinessException.conflict("Courriel " + req.courriel() + " déjà utilisé");
        }
        appliquer(p, req);
        return repository.save(p);
    }

    @Transactional
    public Patient changerStatut(Long id, StatutPatient statut) {
        Patient p = charger(id);
        p.setStatut(statut);
        return repository.save(p);
    }

    private void appliquer(Patient p, PatientRequest req) {
        p.setMatricule(req.matricule());
        p.setNom(req.nom());
        p.setPrenom(req.prenom());
        p.setDateNaissance(req.dateNaissance());
        p.setTelephone(req.telephone());
        p.setCourriel(req.courriel());
        p.setStatut(req.statutOuDefaut());
    }
}
