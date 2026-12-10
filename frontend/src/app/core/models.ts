/** Contrats REST exposés par la passerelle (cf. dossier-conception/02-modeles-et-contrats.md). */

export type Role = 'SECRETARIAT' | 'PATIENT';
export type StatutPatient = 'ACTIF' | 'INACTIF';
export type StatutCreneau = 'LIBRE' | 'RESERVE' | 'ANNULE';
export type StatutRendezVous = 'CONFIRME' | 'ANNULE';

export interface Session {
  token: string;
  role: Role;
  patientId: number | null;
  nom: string;
  identifiant: string;
  expire: string;
}

export interface Patient {
  id: number;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  telephone: string | null;
  courriel: string;
  statut: StatutPatient;
}

export type PatientRequest = Omit<Patient, 'id'>;

export interface Praticien {
  id: number;
  matricule: string;
  nom: string;
  prenom: string;
  specialite: string;
  siteConsultation: string;
  courriel: string;
  telephone: string | null;
  statut: 'ACTIF' | 'INACTIF';
}

export type PraticienRequest = Omit<Praticien, 'id'>;

export interface PraticienResume {
  id?: number;
  matricule?: string;
  nom: string;
  prenom: string;
  specialite: string;
  siteConsultation: string;
}

export interface Creneau {
  id: number;
  date: string;
  heure: string;
  dureeMin: number;
  statut: StatutCreneau;
  praticien: PraticienResume;
}

export interface RendezVous {
  id: number;
  reference: string;
  patientId: number;
  creneauId: number;
  praticienId: number;
  motif: string;
  statut: StatutRendezVous;
  dateReservation: string;
  dateAnnulation: string | null;
}

export interface RendezVousRequest {
  patientId: number;
  creneauId: number;
  motif: string;
}

export interface EntreeRendezVous {
  reference: string;
  statut: StatutRendezVous;
  creneau: { date: string; heure: string } | null;
  praticien: PraticienResume | null;
}

export interface Agregats {
  total: number;
  confirmes: number;
  annules: number;
}

export interface TableauDeBord {
  patient: Patient;
  prochainsRendezVous: EntreeRendezVous[];
  agregats: Agregats;
  sources: Record<string, string>;
  genereLe: string;
}

export interface HistoriquePatient {
  patient: Patient;
  historique: EntreeRendezVous[];
  agregats: Agregats;
  sources: Record<string, string>;
  genereLe: string;
}

export interface EmailEnvoye {
  id: number;
  destinataire: string;
  sujet: string;
  corps: string;
  typeEvent: string;
  envoyeLe: string;
}

export interface ApiError {
  status: number;
  error?: string;
  message?: string;
  path?: string;
}

/** Évènement affiché dans le panneau « agenda ». */
export interface EvenementAgenda {
  date: string;
  heure: string;
  titre: string;
  detail: string;
  statut?: string;
}
