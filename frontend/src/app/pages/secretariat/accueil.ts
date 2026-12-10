import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { messageErreur } from '../../core/auth.interceptor';
import { aujourdhui, heureCourte, jourLisible, plage } from '../../core/format';
import { Creneau, EvenementAgenda, Patient, RendezVous } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Agenda, Avatar, Statut } from '../../shared/ui';

/** Tableau de bord du secrétariat. */
@Component({
  selector: 'sp-accueil-secretariat',
  imports: [Avatar, Statut, Agenda, FormsModule, RouterLink],
  template: `
    <div class="page avec-panneau">
      <section class="principal">
        <header class="entete">
          <div>
            <h1>Bonjour, Secrétariat</h1>
            <p class="muted">Gérez les rendez-vous du centre et suivez l'activité des praticiens.</p>
          </div>
          <div class="actions">
            <button class="rond" title="Actualiser" (click)="charger()">↻</button>
          </div>
        </header>

        <div class="kpis">
          <div class="kpi jaune">
            <span>Rendez-vous confirmés</span>
            <b>{{ confirmes().length }}</b>
            <i class="kpi-ico">✓</i>
          </div>
          <div class="kpi bleu">
            <span>Créneaux libres</span>
            <b>{{ libres().length }}</b>
            <i class="kpi-ico">◷</i>
          </div>
          <div class="kpi lilas">
            <span>Annulations</span>
            <b>{{ annules() }}</b>
            <i class="kpi-ico">✕</i>
          </div>
        </div>

        <div class="deux-colonnes">
          <div>
            <h3 class="titre-bloc">Prochains rendez-vous</h3>
            <div class="liste">
              @for (r of prochains(); track r.id) {
                <div class="carte ligne">
                  <sp-avatar [prenom]="patientDe(r)?.prenom" [nom]="patientDe(r)?.nom" />
                  <div class="grow">
                    <strong>{{ patientDe(r)?.prenom }} {{ patientDe(r)?.nom }}</strong>
                    <small class="muted">{{ creneauDe(r)?.praticien?.specialite }} · Dr {{ creneauDe(r)?.praticien?.nom }}</small>
                  </div>
                  <div class="droite">
                    <small class="muted">{{ jour(creneauDe(r)?.date) }}</small>
                    <b>{{ heure(creneauDe(r)?.heure) }}</b>
                  </div>
                </div>
              } @empty {
                <div class="carte vide">Aucun rendez-vous confirmé.</div>
              }
            </div>
          </div>

          <div>
            <h3 class="titre-bloc">Patients</h3>
            <div class="carte patients-resume">
              <div class="ligne-haut">
                <span class="grand-chiffre">{{ patients().length }}</span>
                <a class="btn contour petit" routerLink="/secretariat/patients">Voir tout</a>
              </div>
              <div class="sous-ligne">
                <span class="badge">{{ actifs() }}</span> patients actifs
              </div>
              <div class="pile">
                @for (p of patients().slice(0, 4); track p.id) {
                  <sp-avatar [prenom]="p.prenom" [nom]="p.nom" [taille]="38" />
                }
              </div>
            </div>
          </div>
        </div>

        <h3 class="titre-bloc">Créneaux disponibles</h3>
        <div class="carte tableau">
          <table>
            <thead>
              <tr><th>Praticien</th><th>Date</th><th>Horaire</th><th>Site</th><th>Statut</th><th></th></tr>
            </thead>
            <tbody>
              @for (c of creneaux(); track c.id) {
                <tr>
                  <td>
                    <div class="cellule-personne">
                      <sp-avatar [prenom]="c.praticien.prenom" [nom]="c.praticien.nom" [taille]="30" />
                      Dr {{ c.praticien.prenom }} {{ c.praticien.nom }}
                    </div>
                  </td>
                  <td>{{ jour(c.date) }}</td>
                  <td>{{ plage(c.heure, c.dureeMin) }}</td>
                  <td>{{ c.praticien.siteConsultation }}</td>
                  <td><sp-statut [valeur]="c.statut" /></td>
                  <td class="droite">
                    @if (c.statut === 'LIBRE') {
                      <button class="btn sombre petit" (click)="ouvrir(c)">Réserver</button>
                    }
                  </td>
                </tr>
                @if (selection()?.id === c.id) {
                  <tr class="ligne-form">
                    <td colspan="6">
                      <form class="form-ligne" (ngSubmit)="reserver(c)">
                        <select name="patient" [(ngModel)]="patientId" required>
                          <option [ngValue]="null" disabled>Patient…</option>
                          @for (p of patients(); track p.id) {
                            <option [ngValue]="p.id" [disabled]="p.statut === 'INACTIF'">
                              {{ p.prenom }} {{ p.nom }}{{ p.statut === 'INACTIF' ? ' (inactif)' : '' }}
                            </option>
                          }
                        </select>
                        <input name="motif" [(ngModel)]="motif" placeholder="Motif de la consultation" required />
                        <button class="btn sombre petit" type="submit" [disabled]="!patientId || !motif">Confirmer</button>
                        <button class="btn contour petit" type="button" (click)="selection.set(null)">Fermer</button>
                      </form>
                    </td>
                  </tr>
                }
              } @empty {
                <tr><td colspan="6" class="vide">Aucun créneau à venir.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <aside class="panneau">
        <sp-agenda titre="Agenda du centre" [evenements]="agenda()" [(jour)]="jourAgenda" />
        <a class="btn contour plein" routerLink="/secretariat/rendez-vous">Tous les rendez-vous</a>
      </aside>
    </div>
  `,
})
export class AccueilSecretariat implements OnInit {
  private readonly api = inject(ApiService);
  private readonly toast = inject(ToastService);

  protected readonly patients = signal<Patient[]>([]);
  protected readonly creneaux = signal<Creneau[]>([]);
  protected readonly rdv = signal<RendezVous[]>([]);
  protected readonly selection = signal<Creneau | null>(null);
  protected jourAgenda = signal(aujourdhui());
  protected patientId: number | null = null;
  protected motif = '';

  protected readonly jour = jourLisible;
  protected readonly heure = heureCourte;
  protected readonly plage = plage;

  private readonly parPatient = computed(() => new Map(this.patients().map((p) => [p.id, p])));
  private readonly parCreneau = computed(() => new Map(this.creneaux().map((c) => [c.id, c])));

  protected readonly confirmes = computed(() => this.rdv().filter((r) => r.statut === 'CONFIRME'));
  protected readonly annules = computed(() => this.rdv().filter((r) => r.statut === 'ANNULE').length);
  protected readonly libres = computed(() => this.creneaux().filter((c) => c.statut === 'LIBRE'));
  protected readonly actifs = computed(() => this.patients().filter((p) => p.statut === 'ACTIF').length);

  protected readonly prochains = computed(() =>
    [...this.confirmes()]
      .sort((a, b) => this.cle(a).localeCompare(this.cle(b)))
      .slice(0, 4),
  );

  protected readonly agenda = computed<EvenementAgenda[]>(() => [
    ...this.confirmes().map((r) => {
      const c = this.creneauDe(r);
      const p = this.patientDe(r);
      return {
        date: c?.date ?? '',
        heure: heureCourte(c?.heure),
        titre: `${p?.prenom ?? ''} ${p?.nom ?? ''} · Dr ${c?.praticien.nom ?? ''}`,
        detail: r.motif,
        statut: 'CONFIRME',
      };
    }),
    ...this.libres().map((c) => ({
      date: c.date,
      heure: heureCourte(c.heure),
      titre: `Dr ${c.praticien.prenom} ${c.praticien.nom}`,
      detail: c.praticien.specialite,
      statut: 'LIBRE',
    })),
  ]);

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    forkJoin({
      patients: this.api.patients(),
      creneaux: this.api.creneaux(),
      rdv: this.api.rendezVous(),
    }).subscribe({
      next: ({ patients, creneaux, rdv }) => {
        this.patients.set(patients);
        this.creneaux.set([...creneaux].sort((a, b) => `${a.date}${a.heure}`.localeCompare(`${b.date}${b.heure}`)));
        this.rdv.set(rdv);
        const premier = this.creneaux().find((c) => c.date >= aujourdhui());
        if (premier) this.jourAgenda.set(premier.date);
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected patientDe(r: RendezVous): Patient | undefined {
    return this.parPatient().get(r.patientId);
  }
  protected creneauDe(r: RendezVous): Creneau | undefined {
    return this.parCreneau().get(r.creneauId);
  }

  protected ouvrir(c: Creneau): void {
    this.selection.set(c);
    this.patientId = null;
    this.motif = '';
  }

  protected reserver(c: Creneau): void {
    if (!this.patientId) return;
    this.api.reserver({ patientId: this.patientId, creneauId: c.id, motif: this.motif }).subscribe({
      next: (r) => {
        this.toast.succes(`Rendez-vous ${r.reference} confirmé`);
        this.selection.set(null);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  private cle(r: RendezVous): string {
    const c = this.creneauDe(r);
    return `${c?.date ?? '9'}${c?.heure ?? ''}`;
  }
}
