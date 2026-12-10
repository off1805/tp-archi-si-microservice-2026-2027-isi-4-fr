package fr.santeplus.praticien.repo;

import fr.santeplus.praticien.domain.Creneau;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.time.LocalTime;

public interface CreneauRepository extends JpaRepository<Creneau, Long>, JpaSpecificationExecutor<Creneau> {

    /** Contrôle d'unicité métier avant création (409). */
    boolean existsByPraticienIdAndDateAndHeure(Long praticienId, LocalDate date, LocalTime heure);
}
