package fr.santeplus.composite.service;

import feign.FeignException;
import fr.santeplus.composite.client.CreneauClient;
import fr.santeplus.composite.client.PatientClient;
import fr.santeplus.composite.client.PraticienClient;
import fr.santeplus.composite.client.RendezVousClient;
import fr.santeplus.composite.model.AgregatsDto;
import fr.santeplus.composite.model.CreneauDto;
import fr.santeplus.composite.model.EntreeRendezVous;
import fr.santeplus.composite.model.HistoriquePatientDto;
import fr.santeplus.composite.model.PatientDto;
import fr.santeplus.composite.model.PraticienDto;
import fr.santeplus.composite.model.RendezVousDto;
import fr.santeplus.composite.model.TableauDeBordDto;
import fr.santeplus.composite.web.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Agrégation en lecture du tableau de bord patient (dossier de conception §5.2).
 *
 * <p><b>Dégradation gracieuse</b> : chaque appel amont est enveloppé dans un
 * try/catch ; en cas d'échec, la clé correspondante de {@code sources} passe en
 * {@code DEGRADE} et l'agrégation est renvoyée partiellement — le composite ne
 * rate jamais à cause d'un service tiers (isolation des pannes).</p>
 *
 * <p>Seule exception : le service Patients répondant 404, la requête est
 * effectivement refusée en 404 avec l'enveloppe d'erreur commune.</p>
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);

    private static final String OK = "OK";
    private static final String DEGRADE = "DEGRADE";
    private static final String STATUT_CONFIRME = "CONFIRME";
    private static final String STATUT_ANNULE = "ANNULE";

    private final PatientClient patientClient;
    private final RendezVousClient rendezVousClient;
    private final PraticienClient praticienClient;
    private final CreneauClient creneauClient;

    public DashboardService(PatientClient patientClient,
                            RendezVousClient rendezVousClient,
                            PraticienClient praticienClient,
                            CreneauClient creneauClient) {
        this.patientClient = patientClient;
        this.rendezVousClient = rendezVousClient;
        this.praticienClient = praticienClient;
        this.creneauClient = creneauClient;
    }

    /** GET /api/tableau-de-bord/patients/{id} — vue « prochains rendez-vous ». */
    public TableauDeBordDto tableauDeBord(Long patientId) {
        Map<String, String> sources = nouvellesSources();

        PatientDto patient = chargerPatient(patientId, sources);
        List<RendezVousDto> rendezVous = chargerRendezVous(patientId, null, null, null, sources);

        List<EntreeRendezVous> entrees = assemblerEntrees(rendezVous, sources);
        List<EntreeRendezVous> prochains = entrees.stream()
                .filter(this::estProchain)
                .sorted(Comparator.comparing(
                        (EntreeRendezVous e) -> e.creneau() == null || e.creneau().date() == null
                                ? LocalDate.MAX
                                : e.creneau().date()))
                .toList();

        return new TableauDeBordDto(patient, prochains, agreger(rendezVous), sources, Instant.now());
    }

    /** GET /api/tableau-de-bord/patients/{id}/rendez-vous — historique filtré (période + statut). */
    public HistoriquePatientDto historique(Long patientId, LocalDate du, LocalDate au, String statut) {
        Map<String, String> sources = nouvellesSources();

        PatientDto patient = chargerPatient(patientId, sources);
        List<RendezVousDto> rendezVous = chargerRendezVous(patientId, du, au, statut, sources);
        List<EntreeRendezVous> entrees = assemblerEntrees(rendezVous, sources);

        return new HistoriquePatientDto(patient, entrees, agreger(rendezVous), sources, Instant.now());
    }

    // --- Appels amont, chacun isolé (dégradation gracieuse) ------------------

    /**
     * Fiche patient. Un 404 amont est propagé tel quel (enveloppe locale identique) ;
     * toute autre panne met la source {@code patients} en {@code DEGRADE} et le
     * bloc {@code patient} reste {@code null} dans la réponse partielle.
     */
    private PatientDto chargerPatient(Long patientId, Map<String, String> sources) {
        try {
            return patientClient.charger(patientId);
        } catch (FeignException.NotFound e) {
            throw BusinessException.notFound("Patient " + patientId + " introuvable");
        } catch (Exception e) {
            log.warn("patient-service injoignable (patientId={}) : sources.patients=DEGRADE — {}",
                    patientId, e.getMessage());
            sources.put("patients", DEGRADE);
            return null;
        }
    }

    /** Liste des rendez-vous du patient ; panne amont → liste vide + {@code sources.rendezVous=DEGRADE}. */
    private List<RendezVousDto> chargerRendezVous(Long patientId, LocalDate du, LocalDate au,
                                                  String statut, Map<String, String> sources) {
        try {
            // Dates transmises en ISO (yyyy-MM-dd) : LocalDate.toString() est indépendant de la locale.
            List<RendezVousDto> liste = rendezVousClient.lister(patientId, statut,
                    du == null ? null : du.toString(),
                    au == null ? null : au.toString());
            return liste == null ? List.of() : liste;
        } catch (Exception e) {
            log.warn("rendezvous-service injoignable (patientId={}) : sources.rendezVous=DEGRADE — {}",
                    patientId, e.getMessage());
            sources.put("rendezVous", DEGRADE);
            return List.of();
        }
    }

    // --- Enrichissement des entrées ------------------------------------------

    /**
     * Construit les entrées du tableau de bord : résumé créneau (intégré à la
     * réponse rendez-vous ou récupéré via {@code /api/creneaux/{id}}) et fiche
     * praticien. Toute panne praticien-service met {@code sources.praticiens}
     * en {@code DEGRADE} sans supprimer les autres entrées.
     */
    private List<EntreeRendezVous> assemblerEntrees(List<RendezVousDto> rendezVous,
                                                    Map<String, String> sources) {
        // Mise en cache locale à la requête : un même praticien / créneau n'est appelé qu'une fois.
        Map<Long, Optional<PraticienDto>> praticiensCache = new HashMap<>();
        Map<Long, Optional<CreneauDto>> creneauxCache = new HashMap<>();

        List<EntreeRendezVous> entrees = new ArrayList<>();
        for (RendezVousDto rdv : rendezVous) {
            CreneauDto creneau = chargerCreneau(rdv, creneauxCache, sources);
            PraticienDto praticien = chargerPraticien(rdv, praticiensCache, sources);

            entrees.add(new EntreeRendezVous(
                    rdv.reference(),
                    rdv.statut(),
                    creneau == null ? null : new EntreeRendezVous.CreneauResume(creneau.date(), creneau.heure()),
                    praticien == null
                            ? null
                            : new EntreeRendezVous.PraticienResume(
                                    praticien.nom(), praticien.prenom(),
                                    praticien.specialite(), praticien.siteConsultation())));
        }
        return entrees;
    }

    private CreneauDto chargerCreneau(RendezVousDto rdv, Map<Long, Optional<CreneauDto>> cache,
                                      Map<String, String> sources) {
        if (rdv.creneau() != null) {
            return rdv.creneau();
        }
        if (rdv.creneauId() == null) {
            return null;
        }
        Optional<CreneauDto> memo = cache.get(rdv.creneauId());
        if (memo != null) {
            return memo.orElse(null);
        }
        try {
            CreneauDto creneau = creneauClient.charger(rdv.creneauId());
            cache.put(rdv.creneauId(), Optional.ofNullable(creneau));
            return creneau;
        } catch (Exception e) {
            log.warn("praticien-service (créneau {}) injoignable : sources.praticiens=DEGRADE — {}",
                    rdv.creneauId(), e.getMessage());
            sources.put("praticiens", DEGRADE);
            cache.put(rdv.creneauId(), Optional.empty());
            return null;
        }
    }

    private PraticienDto chargerPraticien(RendezVousDto rdv, Map<Long, Optional<PraticienDto>> cache,
                                          Map<String, String> sources) {
        if (rdv.praticienId() == null) {
            return null;
        }
        Optional<PraticienDto> memo = cache.get(rdv.praticienId());
        if (memo != null) {
            return memo.orElse(null);
        }
        try {
            PraticienDto praticien = praticienClient.charger(rdv.praticienId());
            cache.put(rdv.praticienId(), Optional.ofNullable(praticien));
            return praticien;
        } catch (Exception e) {
            log.warn("praticien-service (praticien {}) injoignable : sources.praticiens=DEGRADE — {}",
                    rdv.praticienId(), e.getMessage());
            sources.put("praticiens", DEGRADE);
            cache.put(rdv.praticienId(), Optional.empty());
            return null;
        }
    }

    // --- Agrégats / filtres ---------------------------------------------------

    /** Compteurs total / confirmés / annulés calculés sur la liste retournée. */
    private AgregatsDto agreger(List<RendezVousDto> rendezVous) {
        int confirmes = 0;
        int annules = 0;
        for (RendezVousDto rdv : rendezVous) {
            if (STATUT_CONFIRME.equalsIgnoreCase(rdv.statut())) {
                confirmes++;
            } else if (STATUT_ANNULE.equalsIgnoreCase(rdv.statut())) {
                annules++;
            }
        }
        return new AgregatsDto(rendezVous.size(), confirmes, annules);
    }

    /** Prochain rendez-vous : confirmé et à venir (date du créneau ≥ aujourd'hui, ou inconnue en mode dégradé). */
    private boolean estProchain(EntreeRendezVous entree) {
        if (!STATUT_CONFIRME.equalsIgnoreCase(entree.statut())) {
            return false;
        }
        LocalDate date = entree.creneau() == null ? null : entree.creneau().date();
        return date == null || !date.isBefore(LocalDate.now());
    }

    /** État initial des trois sources amont, dans l'ordre du dossier §5.2. */
    private Map<String, String> nouvellesSources() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put("patients", OK);
        sources.put("rendezVous", OK);
        sources.put("praticiens", OK);
        return sources;
    }
}
