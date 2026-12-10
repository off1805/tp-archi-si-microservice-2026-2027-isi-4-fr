import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { messageErreur } from '../../core/auth.interceptor';
import { heureCourte, jourLisible } from '../../core/format';
import { HistoriquePatient } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Avatar, Statut } from '../../shared/ui';

/** Historique sur une période, filtré par statut (service composite). */
@Component({
  selector: 'sp-historique',
  imports: [FormsModule, Avatar, Statut],
  template: `
    <div class="page">
      <header class="entete">
        <div>
          <h1>Historique</h1>
          <p class="muted">Vos rendez-vous sur une période, filtrés par statut.</p>
        </div>
      </header>

      <div class="filtres">
        <label class="inline">Du <input type="date" [(ngModel)]="du" (change)="charger()" /></label>
        <label class="inline">Au <input type="date" [(ngModel)]="au" (change)="charger()" /></label>
        <select [(ngModel)]="statut" (ngModelChange)="charger()">
          <option value="">Tous les statuts</option>
          <option value="CONFIRME">Confirmés</option>
          <option value="ANNULE">Annulés</option>
        </select>
        <button class="btn contour petit" (click)="reinitialiser()">Réinitialiser</button>
      </div>

      @if (resultat(); as r) {
        <div class="kpis petits">
          <div class="kpi jaune"><span>Total</span><b>{{ r.agregats.total }}</b></div>
          <div class="kpi bleu"><span>Confirmés</span><b>{{ r.agregats.confirmes }}</b></div>
          <div class="kpi lilas"><span>Annulés</span><b>{{ r.agregats.annules }}</b></div>
        </div>

        <div class="carte tableau">
          <table>
            <thead><tr><th>Référence</th><th>Praticien</th><th>Spécialité</th><th>Date</th><th>Heure</th><th>Statut</th></tr></thead>
            <tbody>
              @for (e of r.historique; track e.reference) {
                <tr>
                  <td><code>{{ e.reference }}</code></td>
                  <td>
                    <div class="cellule-personne">
                      <sp-avatar [prenom]="e.praticien?.prenom" [nom]="e.praticien?.nom" [taille]="30" />
                      Dr {{ e.praticien?.prenom }} {{ e.praticien?.nom }}
                    </div>
                  </td>
                  <td>{{ e.praticien?.specialite }}</td>
                  <td>{{ jour(e.creneau?.date) }}</td>
                  <td>{{ heure(e.creneau?.heure) }}</td>
                  <td><sp-statut [valeur]="e.statut" /></td>
                </tr>
              } @empty {
                <tr><td colspan="6" class="vide">Aucun rendez-vous sur cette période.</td></tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
})
export class HistoriquePage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly resultat = signal<HistoriquePatient | null>(null);
  protected du = '';
  protected au = '';
  protected statut = '';

  protected readonly jour = jourLisible;
  protected readonly heure = heureCourte;

  ngOnInit(): void {
    this.charger();
  }

  protected reinitialiser(): void {
    this.du = '';
    this.au = '';
    this.statut = '';
    this.charger();
  }

  protected charger(): void {
    const id = this.auth.session()?.patientId;
    if (!id) return;
    this.api.historique(id, { du: this.du, au: this.au, statut: this.statut }).subscribe({
      next: (r) => this.resultat.set(r),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
