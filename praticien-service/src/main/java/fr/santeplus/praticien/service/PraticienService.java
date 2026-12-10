package fr.santeplus.praticien.service;

import fr.santeplus.praticien.domain.Praticien;
import fr.santeplus.praticien.domain.StatutPraticien;
import fr.santeplus.praticien.repo.PraticienRepository;
import fr.santeplus.praticien.web.BusinessException;
import fr.santeplus.praticien.web.dto.PraticienRequest;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Règles du service Praticiens : unicité du matricule et du courriel,
 * recherche par spécialité / texte libre / statut (dossier §2.3).
 */
@Service
public class PraticienService {

    private final PraticienRepository repository;

    public PraticienService(PraticienRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Praticien> lister(String specialite, String q, StatutPraticien statut) {
        Specification<Praticien> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (statut != null) {
                predicates.add(cb.equal(root.get("statut"), statut));
            }
            if (specialite != null && !specialite.isBlank()) {
                String pattern = "%" + specialite.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("specialite")), pattern));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("nom")), pattern),
                        cb.like(cb.lower(root.get("prenom")), pattern),
                        cb.like(cb.lower(root.get("matricule")), pattern)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, Sort.by("nom").ascending());
    }

    @Transactional(readOnly = true)
    public Praticien charger(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Praticien " + id + " introuvable"));
    }

    @Transactional
    public Praticien creer(PraticienRequest req) {
        if (repository.existsByMatricule(req.matricule())) {
            throw BusinessException.conflict("Matricule " + req.matricule() + " déjà utilisé");
        }
        if (repository.existsByCourrielIgnoreCase(req.courriel())) {
            throw BusinessException.conflict("Courriel " + req.courriel() + " déjà utilisé");
        }
        Praticien p = new Praticien();
        appliquer(p, req);
        return repository.save(p);
    }

    @Transactional
    public Praticien modifier(Long id, PraticienRequest req) {
        Praticien p = charger(id);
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

    private void appliquer(Praticien p, PraticienRequest req) {
        p.setMatricule(req.matricule());
        p.setNom(req.nom());
        p.setPrenom(req.prenom());
        p.setSpecialite(req.specialite());
        p.setSiteConsultation(req.siteConsultation());
        p.setCourriel(req.courriel());
        p.setTelephone(req.telephone());
        p.setStatut(req.statutOuDefaut());
    }
}
