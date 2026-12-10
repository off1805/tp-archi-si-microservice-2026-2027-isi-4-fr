package fr.santeplus.rendezvous.domain;

/**
 * Statut d'un rendez-vous (dossier de conception §3.2).
 * {@code CONFIRME} verrouille le créneau ; {@code ANNULE} le libère.
 */
public enum StatutRendezVous {
    CONFIRME,
    ANNULE
}
