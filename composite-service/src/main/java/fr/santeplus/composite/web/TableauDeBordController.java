package fr.santeplus.composite.web;

import fr.santeplus.composite.model.HistoriquePatientDto;
import fr.santeplus.composite.model.TableauDeBordDto;
import fr.santeplus.composite.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Contrat REST du service Composite (dossier de conception §5.2) :
 * agrégation en lecture du tableau de bord patient, sans stockage propre.
 */
@RestController
@RequestMapping("/api/tableau-de-bord")
public class TableauDeBordController {

    /** Statuts acceptés par le filtre d'historique. */
    private static final List<String> STATUTS_VALIDES = List.of("CONFIRME", "ANNULE");

    private final DashboardService service;

    public TableauDeBordController(DashboardService service) {
        this.service = service;
    }

    /** Vue d'ensemble : fiche patient + prochains rendez-vous + agrégats + état des sources. */
    @GetMapping("/patients/{id}")
    public TableauDeBordDto tableauDeBord(@PathVariable("id") Long id) {
        return service.tableauDeBord(id);
    }

    /**
     * Historique des rendez-vous du patient, filtré par période et par statut
     * (filtres transmis tels quels à rendezvous-service).
     *
     * <p>Erreurs : {@code 400} si {@code du} &gt; {@code au}, si une date n'est pas
     * au format {@code YYYY-MM-DD} ou si le statut n'est ni CONFIRME ni ANNULE ;
     * {@code 404} si le patient est inconnu.</p>
     */
    @GetMapping("/patients/{id}/rendez-vous")
    public HistoriquePatientDto historique(@PathVariable("id") Long id,
                                           @RequestParam(required = false) String du,
                                           @RequestParam(required = false) String au,
                                           @RequestParam(required = false) String statut) {
        LocalDate dateDu = parserDate(du, "du");
        LocalDate dateAu = parserDate(au, "au");
        if (dateDu != null && dateAu != null && dateDu.isAfter(dateAu)) {
            throw BusinessException.badRequest(
                    "la période est invalide : du (" + du + ") doit précéder au (" + au + ")");
        }

        String statutNettoye = (statut == null || statut.isBlank()) ? null : statut.trim().toUpperCase(Locale.ROOT);
        if (statutNettoye != null && !STATUTS_VALIDES.contains(statutNettoye)) {
            throw BusinessException.badRequest("statut invalide : CONFIRME ou ANNULE attendu");
        }

        return service.historique(id, dateDu, dateAu, statutNettoye);
    }

    /** Parse une date de période ; format attendu {@code YYYY-MM-DD} (400 sinon). */
    private LocalDate parserDate(String valeur, String param) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valeur.trim());
        } catch (DateTimeParseException e) {
            throw BusinessException.badRequest(
                    "paramètre '" + param + "' invalide : format attendu YYYY-MM-DD");
        }
    }
}
