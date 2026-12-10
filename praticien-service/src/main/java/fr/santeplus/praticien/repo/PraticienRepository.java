package fr.santeplus.praticien.repo;

import fr.santeplus.praticien.domain.Praticien;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface PraticienRepository extends JpaRepository<Praticien, Long>, JpaSpecificationExecutor<Praticien> {

    Optional<Praticien> findByMatricule(String matricule);

    boolean existsByMatricule(String matricule);

    boolean existsByCourrielIgnoreCase(String courriel);
}
