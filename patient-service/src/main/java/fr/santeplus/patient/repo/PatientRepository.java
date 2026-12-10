package fr.santeplus.patient.repo;

import fr.santeplus.patient.domain.Patient;
import fr.santeplus.patient.domain.StatutPatient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    Optional<Patient> findByMatricule(String matricule);

    Optional<Patient> findByCourrielIgnoreCase(String courriel);

    List<Patient> findByStatut(StatutPatient statut);

    List<Patient> findByStatutAndNomContainingIgnoreCase(StatutPatient statut, String nom);

    List<Patient> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom);

    boolean existsByMatricule(String matricule);

    boolean existsByCourrielIgnoreCase(String courriel);
}
