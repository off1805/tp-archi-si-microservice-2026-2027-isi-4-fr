package fr.santeplus.praticien.service;

import fr.santeplus.praticien.domain.Creneau;
import fr.santeplus.praticien.domain.Praticien;
import fr.santeplus.praticien.domain.StatutCreneau;
import fr.santeplus.praticien.repo.CreneauRepository;
import fr.santeplus.praticien.repo.PraticienRepository;
import fr.santeplus.praticien.web.BusinessException;
import fr.santeplus.praticien.web.dto.CreneauRequest;
import fr.santeplus.praticien.web.dto.CreneauResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Règles du service Praticiens sur les créneaux : unicité (date, heure, praticien),
 * filtrage depuis / jusqu'au / statut, et mise à jour « en miroir » du statut
 * demandée par Rendez-vous (meilleur effort, jamais source de vérité — §2.2).
 */
@Service
public class CreneauService {

    private final CreneauRepository repository;
    private final PraticienRepository praticienRepository;

    public CreneauService(CreneauRepository repository, PraticienRepository praticienRepository) {
        this.repository = repository;
        this.praticienRepository = praticienRepository;
    }

    @Transactional
    public CreneauResponse creer(Long praticienId, CreneauRequest req) {
        Praticien praticien = chargerPraticien(praticienId);
        if (repository.existsByPraticienIdAndDateAndHeure(praticienId, req.date(), req.heure())) {
            throw BusinessException.conflict(
                    "Créneau " + req.date() + " " + req.heure() + " déjà présent pour le praticien " + praticienId);
        }
        Creneau creneau = new Creneau();
        creneau.setDate(req.date());
        creneau.setHeure(req.heure());
        creneau.setDureeMin(req.dureeOuDefaut());
        creneau.setPraticienId(praticienId);
        creneau.setStatut(StatutCreneau.LIBRE);
        Creneau saved = repository.save(creneau);
        return CreneauResponse.from(saved, praticien);
    }

    @Transactional(readOnly = true)
    public List<CreneauResponse> listerParPraticien(Long praticienId, LocalDate depuis,
                                                    LocalDate jusquau, StatutCreneau statut) {
        chargerPraticien(praticienId);
        return repository.findAll(filtre(praticienId, depuis, jusquau, statut),
                        Sort.by("date").ascending().and(Sort.by("heure").ascending()))
                .stream()
                .map(this::versResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CreneauResponse> lister(LocalDate depuis, LocalDate jusquau, StatutCreneau statut) {
        return repository.findAll(filtre(null, depuis, jusquau, statut),
                        Sort.by("date").ascending().and(Sort.by("heure").ascending()))
                .stream()
                .map(this::versResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CreneauResponse charger(Long id) {
        return repository.findById(id)
                .map(this::versResponse)
                .orElseThrow(() -> BusinessException.notFound("Créneau " + id + " introuvable"));
    }

    @Transactional
    public CreneauResponse changerStatut(Long id, StatutCreneau statut) {
        Creneau creneau = repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Créneau " + id + " introuvable"));
        creneau.setStatut(statut);
        return versResponse(repository.save(creneau));
    }

    // --- Internes ----------------------------------------------------------

    private Praticien chargerPraticien(Long praticienId) {
        return praticienRepository.findById(praticienId)
                .orElseThrow(() -> BusinessException.notFound("Praticien " + praticienId + " introuvable"));
    }

    /** Construit le filtre dynamique depuis / jusqu'au / statut (paramètres optionnels). */
    private Specification<Creneau> filtre(Long praticienId, LocalDate depuis,
                                          LocalDate jusquau, StatutCreneau statut) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (praticienId != null) {
                predicates.add(cb.equal(root.get("praticienId"), praticienId));
            }
            if (depuis != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("date"), depuis));
            }
            if (jusquau != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("date"), jusquau));
            }
            if (statut != null) {
                predicates.add(cb.equal(root.get("statut"), statut));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private CreneauResponse versResponse(Creneau creneau) {
        return CreneauResponse.from(creneau, chargerPraticien(creneau.getPraticienId()));
    }
}
