import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Creneau,
  EmailEnvoye,
  HistoriquePatient,
  Patient,
  PatientRequest,
  Praticien,
  PraticienRequest,
  RendezVous,
  RendezVousRequest,
  StatutPatient,
  TableauDeBord,
} from './models';

/** Filtres optionnels : les valeurs vides ne sont pas transmises. */
function params(filtres: Record<string, string | number | null | undefined>): HttpParams {
  let p = new HttpParams();
  for (const [cle, valeur] of Object.entries(filtres)) {
    if (valeur !== null && valeur !== undefined && valeur !== '') p = p.set(cle, String(valeur));
  }
  return p;
}

/** Accès à l'API — tous les appels passent par la passerelle (/api/**). */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  // --- Patients -------------------------------------------------------------
  patients(q?: string, statut?: StatutPatient | ''): Observable<Patient[]> {
    return this.http.get<Patient[]>('/api/patients', { params: params({ q, statut }) });
  }
  patient(id: number): Observable<Patient> {
    return this.http.get<Patient>(`/api/patients/${id}`);
  }
  creerPatient(p: PatientRequest): Observable<Patient> {
    return this.http.post<Patient>('/api/patients', p);
  }
  modifierPatient(id: number, p: PatientRequest): Observable<Patient> {
    return this.http.put<Patient>(`/api/patients/${id}`, p);
  }
  changerStatutPatient(id: number, statut: StatutPatient): Observable<Patient> {
    return this.http.patch<Patient>(`/api/patients/${id}/statut`, null, { params: params({ statut }) });
  }

  // --- Praticiens & créneaux -----------------------------------------------
  praticiens(q?: string): Observable<Praticien[]> {
    return this.http.get<Praticien[]>('/api/praticiens', { params: params({ q }) });
  }
  creerPraticien(p: PraticienRequest): Observable<Praticien> {
    return this.http.post<Praticien>('/api/praticiens', p);
  }
  modifierPraticien(id: number, p: PraticienRequest): Observable<Praticien> {
    return this.http.put<Praticien>(`/api/praticiens/${id}`, p);
  }
  creneauxPraticien(id: number): Observable<Creneau[]> {
    return this.http.get<Creneau[]>(`/api/praticiens/${id}/creneaux`);
  }
  creerCreneau(praticienId: number, c: { date: string; heure: string; dureeMin: number }): Observable<Creneau> {
    return this.http.post<Creneau>(`/api/praticiens/${praticienId}/creneaux`, c);
  }
  creneaux(statut?: string, depuis?: string): Observable<Creneau[]> {
    return this.http.get<Creneau[]>('/api/creneaux', { params: params({ statut, depuis }) });
  }

  // --- Rendez-vous ----------------------------------------------------------
  rendezVous(f: { patientId?: number | null; statut?: string; du?: string; au?: string } = {}): Observable<RendezVous[]> {
    return this.http.get<RendezVous[]>('/api/rendez-vous', { params: params(f) });
  }
  reserver(req: RendezVousRequest): Observable<RendezVous> {
    return this.http.post<RendezVous>('/api/rendez-vous', req);
  }
  /** Variante qui renvoie la réponse HTTP complète (démonstration 201 / 409). */
  reserverBrut(req: RendezVousRequest): Observable<HttpResponse<RendezVous>> {
    return this.http.post<RendezVous>('/api/rendez-vous', req, { observe: 'response' });
  }
  annuler(id: number): Observable<RendezVous> {
    return this.http.delete<RendezVous>(`/api/rendez-vous/${id}`);
  }

  // --- Composite (tableau de bord patient) ----------------------------------
  tableauDeBord(patientId: number): Observable<TableauDeBord> {
    return this.http.get<TableauDeBord>(`/api/tableau-de-bord/patients/${patientId}`);
  }
  historique(patientId: number, f: { du?: string; au?: string; statut?: string }): Observable<HistoriquePatient> {
    return this.http.get<HistoriquePatient>(`/api/tableau-de-bord/patients/${patientId}/rendez-vous`, {
      params: params(f),
    });
  }

  // --- Notifications --------------------------------------------------------
  journalNotifications(): Observable<EmailEnvoye[]> {
    return this.http.get<EmailEnvoye[]>('/api/notifications/journal');
  }
}
