package fr.santeplus.praticien.web;

import fr.santeplus.praticien.domain.Praticien;
import fr.santeplus.praticien.domain.StatutCreneau;
import fr.santeplus.praticien.domain.StatutPraticien;
import fr.santeplus.praticien.service.CreneauService;
import fr.santeplus.praticien.service.PraticienService;
import fr.santeplus.praticien.web.dto.CreneauRequest;
import fr.santeplus.praticien.web.dto.CreneauResponse;
import fr.santeplus.praticien.web.dto.PraticienRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrat REST du service Praticiens (dossier de conception §2.3).
 * Les créneaux du praticien sont exposés ici ; l'accès transversal
 * {@code /api/creneaux} est porté par {@link CreneauController}.
 */
@RestController
@RequestMapping("/api/praticiens")
public class PraticienController {

    private final PraticienService service;
    private final CreneauService creneauService;

    public PraticienController(PraticienService service, CreneauService creneauService) {
        this.service = service;
        this.creneauService = creneauService;
    }

    @PostMapping
    public ResponseEntity<Praticien> creer(@Valid @RequestBody PraticienRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(req));
    }

    @GetMapping
    public List<Praticien> lister(@RequestParam(required = false) String specialite,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) StatutPraticien statut) {
        return service.lister(specialite, q, statut);
    }

    @GetMapping("/{id}")
    public Praticien charger(@PathVariable Long id) {
        return service.charger(id);
    }

    @PutMapping("/{id}")
    public Praticien modifier(@PathVariable Long id, @Valid @RequestBody PraticienRequest req) {
        return service.modifier(id, req);
    }

    @PostMapping("/{id}/creneaux")
    public ResponseEntity<CreneauResponse> creerCreneau(@PathVariable Long id,
                                                        @Valid @RequestBody CreneauRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(creneauService.creer(id, req));
    }

    @GetMapping("/{id}/creneaux")
    public List<CreneauResponse> listerCreneaux(@PathVariable Long id,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depuis,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate jusquau,
                                                @RequestParam(required = false) StatutCreneau statut) {
        return creneauService.listerParPraticien(id, depuis, jusquau, statut);
    }
}
