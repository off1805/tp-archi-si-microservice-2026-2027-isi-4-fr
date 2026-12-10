import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { catchError, forkJoin, map, of } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { messageErreur } from '../../core/auth.interceptor';
import { heureCourte, horodatage, jourLisible } from '../../core/format';
import { Creneau, Patient, RendezVous } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Avatar, Statut } from '../../shared/ui';

interface ResultatConcurrent {
  patient: string;
  code: number;
  message: string;
}

/** Réservation, annulation, historique filtré et démonstration du conflit 409. */
@Component({
  selector: 'sp-rendez-vous',
  imports: [FormsModule, Avatar, Statut],
  template: `
    <div class="page">
      <header class="entete">
        <div>
          <h1>Rendez-vous</h1>
          <p class="muted">Réserver un créneau, annuler, consulter l'historique par période et par statut.</p>
        </div>
        <button class="rond" title="Actualiser" (click)="charger()">↻</button>
      </header>

      <div class="deux-colonnes">
        <div class="carte bloc">
          <h3>Nouvelle réservation</h3>
          <form class="form-grille" (ngSubmit)="reserver()">
            <label>Patient
              <select name="patient" [(ngModel)]="form.patientId" required>
                <option [ngValue]="null" disabled>Choisir…</option>
                @for (p of patients(); track p.id) {
                  <option [ngValue]="p.id">{{ p.prenom }} {{ p.nom }}{{ p.statut === 'INACTIF' ? ' (inactif)' : '' }}</option>
                }
              </select>
            </label>
            <label>Créneau libre
              <select name="creneau" [(ngModel)]="form.creneauId" required>
                <option [ngValue]="null" disabled>Choisir…</option>
                @for (c of libres(); track c.id) {
                  <option [ngValue]="c.id">#{{ c.id }} · {{ jour(c.date) }} {{ heure(c.heure) }} · Dr {{ c.praticien.nom }}</option>
                }
              </select>
            </label>
            <label class="pleine">Motif
              <input name="motif" [(ngModel)]="form.motif" required maxlength="200" placeholder="Contrôle annuel" />
            </label>
            <button class="btn sombre" type="submit" [disabled]="!form.patientId || !form.creneauId || !form.motif">Réserver</button>
          </form>
        </div>

        <div class="carte bloc">
          <h3>Règle métier : réservations simultanées</h3>
          <p class="muted">Deux patients demandent le même créneau au même instant : une requête obtient <b>201</b>, l'autre <b>409</b>, même avec deux instances de Rendez-vous.</p>
          <div class="form-ligne">
            <select name="creneauConflit" [(ngModel)]="creneauConflit">
              <option [ngValue]="null" disabled>Créneau…</option>
              @for (c of libres(); track c.id) {
                <option [ngValue]="c.id">#{{ c.id }} · {{ jour(c.date) }} {{ heure(c.heure) }}</option>
              }
            </select>
            <button class="btn sombre" (click)="concurrence()" [disabled]="!creneauConflit || enCours()">Lancer 2 requêtes</button>
          </div>
          @if (resultats().length) {
            <div class="resultats">
              @for (r of resultats(); track $index) {
                <div class="resultat" [class.ok]="r.code === 201" [class.ko]="r.code !== 201">
                  <b>HTTP {{ r.code }}</b><span>{{ r.patient }}</span><small>{{ r.message }}</small>
                </div>
              }
            </div>
          }
        </div>
      </div>

      <h3 class="titre-bloc">Historique</h3>
      <div class="filtres">
        <select [(ngModel)]="filtre.patientId" (ngModelChange)="charger()">
          <option [ngValue]="null">Tous les patients</option>
          @for (p of patients(); track p.id) {
            <option [ngValue]="p.id">{{ p.prenom }} {{ p.nom }}</option>
          }
        </select>
        <select [(ngModel)]="filtre.statut" (ngModelChange)="charger()">
          <option value="">Tous les statuts</option>
          <option value="CONFIRME">Confirmés</option>
          <option value="ANNULE">Annulés</option>
        </select>
        <label class="inline">Du <input type="date" [(ngModel)]="filtre.du" (change)="charger()" /></label>
        <label class="inline">Au <input type="date" [(ngModel)]="filtre.au" (change)="charger()" /></label>
      </div>

      <div class="carte tableau">
        <table>
          <thead>
            <tr><th>Référence</th><th>Patient</th><th>Créneau</th><th>Praticien</th><th>Motif</th><th>Réservé le</th><th>Statut</th><th></th></tr>
          </thead>
          <tbody>
            @for (r of rdv(); track r.id) {
              <tr>
                <td><code>{{ r.reference }}</code></td>
                <td>
                  <div class="cellule-personne">
                    <sp-avatar [prenom]="patientDe(r)?.prenom" [nom]="patientDe(r)?.nom" [taille]="30" />
                    {{ patientDe(r)?.prenom }} {{ patientDe(r)?.nom }}
                  </div>
                </td>
                <td>{{ jour(creneauDe(r)?.date) }} · {{ heure(creneauDe(r)?.heure) }}</td>
                <td>Dr {{ creneauDe(r)?.praticien?.nom }}</td>
                <td>{{ r.motif }}</td>
                <td class="muted">{{ horo(r.dateReservation) }}</td>
                <td><sp-statut [valeur]="r.statut" /></td>
                <td class="droite">
                  @if (r.statut === 'CONFIRME') {
                    <button class="btn contour petit" (click)="annuler(r)">Annuler</button>
                  }
                </td>
              </tr>
            } @empty {
              <tr><td colspan="8" class="vide">Aucun rendez-vous pour ces critères.</td></tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
})
export class RendezVousPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly toast = inject(ToastService);

  protected readonly patients = signal<Patient[]>([]);
  protected readonly creneaux = signal<Creneau[]>([]);
  protected readonly rdv = signal<RendezVous[]>([]);
  protected readonly resultats = signal<ResultatConcurrent[]>([]);
  protected readonly enCours = signal(false);

  protected form: { patientId: number | null; creneauId: number | null; motif: string } = {
    patientId: null,
    creneauId: null,
    motif: '',
  };
  protected filtre: { patientId: number | null; statut: string; du: string; au: string } = {
    patientId: null,
    statut: '',
    du: '',
    au: '',
  };
  protected creneauConflit: number | null = null;

  protected readonly jour = jourLisible;
  protected readonly heure = heureCourte;
  protected readonly horo = horodatage;

  private readonly parPatient = computed(() => new Map(this.patients().map((p) => [p.id, p])));
  private readonly parCreneau = computed(() => new Map(this.creneaux().map((c) => [c.id, c])));
  protected readonly libres = computed(() =>
    this.creneaux()
      .filter((c) => c.statut === 'LIBRE')
      .sort((a, b) => `${a.date}${a.heure}`.localeCompare(`${b.date}${b.heure}`)),
  );

  ngOnInit(): void {
    forkJoin({ patients: this.api.patients(), creneaux: this.api.creneaux() }).subscribe({
      next: ({ patients, creneaux }) => {
        this.patients.set(patients);
        this.creneaux.set(creneaux);
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
    this.charger();
  }

  protected charger(): void {
    this.api.rendezVous(this.filtre).subscribe({
      next: (l) => this.rdv.set(l),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
    this.api.creneaux().subscribe({ next: (c) => this.creneaux.set(c) });
  }

  protected patientDe(r: RendezVous): Patient | undefined {
    return this.parPatient().get(r.patientId);
  }
  protected creneauDe(r: RendezVous): Creneau | undefined {
    return this.parCreneau().get(r.creneauId);
  }

  protected reserver(): void {
    const { patientId, creneauId, motif } = this.form;
    if (!patientId || !creneauId) return;
    this.api.reserver({ patientId, creneauId, motif }).subscribe({
      next: (r) => {
        this.toast.succes(`Rendez-vous ${r.reference} confirmé`);
        this.form = { patientId: null, creneauId: null, motif: '' };
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected annuler(r: RendezVous): void {
    if (!confirm(`Annuler le rendez-vous ${r.reference} ? Le créneau sera libéré.`)) return;
    this.api.annuler(r.id).subscribe({
      next: () => {
        this.toast.succes(`Rendez-vous ${r.reference} annulé — créneau libéré`);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  /** Scénario B : deux POST simultanés sur le même créneau, patients différents. */
  protected concurrence(): void {
    const creneauId = this.creneauConflit;
    const candidats = this.patients().filter((p) => p.statut === 'ACTIF').slice(0, 2);
    if (!creneauId || candidats.length < 2) {
      this.toast.erreur('Il faut deux patients actifs et un créneau libre.');
      return;
    }
    this.enCours.set(true);
    this.resultats.set([]);
    const appels = candidats.map((p) =>
      this.api.reserverBrut({ patientId: p.id, creneauId, motif: 'Test de concurrence' }).pipe(
        map((rep) => ({ patient: `${p.prenom} ${p.nom}`, code: rep.status, message: rep.body?.reference ?? '' })),
        catchError((e: HttpErrorResponse) => of({ patient: `${p.prenom} ${p.nom}`, code: e.status, message: messageErreur(e) })),
      ),
    );
    forkJoin(appels).subscribe((r) => {
      this.resultats.set(r);
      this.enCours.set(false);
      this.creneauConflit = null;
      this.charger();
    });
  }
}
