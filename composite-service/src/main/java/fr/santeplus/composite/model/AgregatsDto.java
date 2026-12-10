package fr.santeplus.composite.model;

/**
 * Agrégats comptés sur la liste de rendez-vous retournée
 * (dossier de conception §5.2 : {@code agregats.total / confirmes / annules}).
 */
public record AgregatsDto(int total, int confirmes, int annules) {
}
