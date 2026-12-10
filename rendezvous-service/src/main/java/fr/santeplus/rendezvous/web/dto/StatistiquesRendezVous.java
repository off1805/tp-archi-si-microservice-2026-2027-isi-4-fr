package fr.santeplus.rendezvous.web.dto;

/**
 * Agrégat {@code GET /api/rendez-vous/statistiques} (dossier §5.2,
 * nœud {@code agregats} du tableau de bord).
 */
public record StatistiquesRendezVous(long total, long confirmes, long annules) {
}
