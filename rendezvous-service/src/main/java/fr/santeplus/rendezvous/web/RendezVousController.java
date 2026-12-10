package fr.santeplus.rendezvous.web;

import fr.santeplus.rendezvous.domain.RendezVous;
import fr.santeplus.rendezvous.domain.StatutRendezVous;
import fr.santeplus.rendezvous.service.AnnulationService;
import fr.santeplus.rendezvous.service.HistoriqueService;
import fr.santeplus.rendezvous.service.ReservationService;
import fr.santeplus.rendezvous.web.dto.RendezVousRequest;
import fr.santeplus.rendezvous.web.dto.RendezVousResponse;
import fr.santeplus.rendezvous.web.dto.StatistiquesRendezVous;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrat REST du service Rendez-vous (dossier de conception §3.3).
 * Routeur : {@code /api/rendez-vous/**} → {@code lb://RENDEZVOUS-SVC}.
 */
@RestController
@RequestMapping("/api/rendez-vous")
public class RendezVousController {

    private final ReservationService reservationService;
    private final AnnulationService annulationService;
    private final HistoriqueService historiqueService;

    public RendezVousController(ReservationService reservationService,
                                AnnulationService annulationService,
                                HistoriqueService historiqueService) {
        this.reservationService = reservationService;
        this.annulationService = annulationService;
        this.historiqueService = historiqueService;
    }

    /** {@code 201} · {@code 400} corps invalide · {@code 404} · {@code 409} · {@code 422} · {@code 503} */
    @PostMapping
    public ResponseEntity<RendezVousResponse> reserver(@Valid @RequestBody RendezVousRequest req,
                                                       @RequestHeader(value = "X-Role", required = false) String role,
                                                       @RequestHeader(value = "X-Patient-Id", required = false) Long patientConnecte) {
        if (estPatient(role) && !req.patientId().equals(patientConnecte)) {
            throw BusinessException.forbidden("Un patient ne peut réserver que pour lui-même");
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.reserver(req));
    }

    /** {@code 200} fiche mise à jour · {@code 404} · {@code 409} déjà annulé */
    @DeleteMapping("/{id}")
    public ResponseEntity<RendezVousResponse> annuler(@PathVariable Long id,
                                                      @RequestHeader(value = "X-Role", required = false) String role,
                                                      @RequestHeader(value = "X-Patient-Id", required = false) Long patientConnecte) {
        if (estPatient(role)) {
            verifierProprietaire(historiqueService.charger(id), patientConnecte);
        }
        return ResponseEntity.ok(annulationService.annuler(id));
    }

    /** {@code 200} fiche · {@code 404} */
    @GetMapping("/{id}")
    public RendezVous charger(@PathVariable Long id,
                              @RequestHeader(value = "X-Role", required = false) String role,
                              @RequestHeader(value = "X-Patient-Id", required = false) Long patientConnecte) {
        RendezVous rdv = historiqueService.charger(id);
        if (estPatient(role)) {
            verifierProprietaire(rdv, patientConnecte);
        }
        return rdv;
    }

    /**
     * Consultation historique : {@code GET /api/rendez-vous?patientId=&statut=&du=YYYY-MM-DD&au=YYYY-MM-DD}.
     * {@code 400} si {@code du} > {@code au} (ou paramètre mal formaté).
     */
    @GetMapping
    public List<RendezVous> lister(
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) StatutRendezVous statut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
            @RequestHeader(value = "X-Role", required = false) String role,
            @RequestHeader(value = "X-Patient-Id", required = false) Long patientConnecte) {
        if (estPatient(role)) {
            patientId = patientConnecte; // un patient ne voit que son propre historique
        }
        if (du != null && au != null && du.isAfter(au)) {
            throw BusinessException.badRequest("la date 'du' doit précéder ou être égale à la date 'au'");
        }
        return historiqueService.lister(patientId, statut, du, au);
    }

    /** {@code 200} dernier rendez-vous du créneau · {@code 204} si aucun */
    @GetMapping("/creneau/{creneauId}")
    public ResponseEntity<RendezVous> parCreneau(@PathVariable Long creneauId,
                                                 @RequestHeader(value = "X-Role", required = false) String role) {
        if (estPatient(role)) {
            throw BusinessException.forbidden("Ressource réservée au secrétariat");
        }
        return historiqueService.parCreneau(creneauId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** {@code 200} {@code {total, confirmes, annules}} — filtrable par {@code patientId}. */
    @GetMapping("/statistiques")
    public StatistiquesRendezVous statistiques(@RequestParam(required = false) Long patientId,
                                               @RequestHeader(value = "X-Role", required = false) String role,
                                               @RequestHeader(value = "X-Patient-Id", required = false) Long patientConnecte) {
        if (estPatient(role)) {
            patientId = patientConnecte;
        }
        return historiqueService.statistiques(patientId);
    }

    // --- Isolation du patient (en-têtes posés par la passerelle, non falsifiables) ---

    private static boolean estPatient(String role) {
        return "PATIENT".equals(role);
    }

    private static void verifierProprietaire(RendezVous rdv, Long patientConnecte) {
        if (patientConnecte == null || !patientConnecte.equals(rdv.getPatientId())) {
            throw BusinessException.forbidden("Accès refusé : ce rendez-vous ne vous appartient pas");
        }
    }
}
