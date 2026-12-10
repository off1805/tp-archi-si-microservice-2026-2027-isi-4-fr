package fr.santeplus.praticien.domain;

/**
 * Statut d'un créneau. Le service Rendez-vous est seul décideur de l'état de
 * réservation : ce champ n'est qu'un miroir de confort (cf. dossier §2.2).
 */
public enum StatutCreneau {
    LIBRE,
    RESERVE,
    ANNULE
}
