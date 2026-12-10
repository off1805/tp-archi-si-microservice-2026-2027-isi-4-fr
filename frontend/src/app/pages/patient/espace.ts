import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { messageErreur } from '../../core/auth.interceptor';
import { aujourdhui, heureCourte, horodatage, jourLisible } from '../../core/format';
import { EvenementAgenda, RendezVous, TableauDeBord } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Agenda, Avatar, Statut } from '../../shared/ui';

/** Vue patient : tableau de bord agrégé par le service composite (fiche + prochains rendez-vous). */
@Component({
  selector: 'sp-espace-patient',
  imports: [Avatar, Statut, Agenda, RouterLink],
  template: `
    <div class="page avec-panneau">
      <section class="principal">
        <header class="entete">
          <div>
            <h1>Bonjour, {{ tdb()?.patient?.prenom ?? '…' }}</h1>
            <p class="muted">Retrouvez vos prochains rendez-vous et l'historique de vos consultations.</p>
          </div>
          <div class="actions">
            <button class="rond" title="Actualiser" (click)="charger()">↻</button>
          </div>
        </header>

        <div class="kpis">
          <div class="kpi jaune"><span>Rendez-vous à venir</span><b>{{ tdb()?.prochainsRendezVous?.length ?? 0 }}</b><i class="kpi-ico">◷</i></div>
          <div class="kpi bleu"><span>Confirmés (total)</span><b>{{ tdb()?.agregats?.confirmes ?? 0 }}</b><i class="kpi-ico">✓</i></div>
          <div class="kpi lilas"><span>Annulés</span><b>{{ tdb()?.agregats?.annules ?? 0 }}</b><i class="kpi-ico">✕</i></div>
        </div>

        <div class="entete-bloc">
          <h3 class="titre-bloc">Mes prochains rendez-vous</h3>
          <a class="btn sombre petit" routerLink="/patient/reserver">+ Prendre rendez-vous</a>
        </div>
        <div class="liste">
          @for (e of tdb()?.prochainsRendezVous ?? []; track e.reference) {
            <div class="carte ligne">
              <sp-avatar [prenom]="e.praticien?.prenom" [nom]="e.praticien?.nom" [taille]="42" />
              <div class="grow">
                <strong>Dr {{ e.praticien?.prenom }} {{ e.praticien?.nom }}</strong>
                <small class="muted">{{ e.praticien?.specialite }} · {{ e.praticien?.siteConsultation }}</small>
              </div>
              <div class="droite">
                <small class="muted">{{ jour(e.creneau?.date) }}</small>
                <b>{{ heure(e.creneau?.heure) }}</b>
              </div>
              <sp-statut [valeur]="e.statut" />
              @if (idDe(e.reference); as id) {
                <button class="btn contour petit" (click)="annuler(id, e.reference)">Annuler</button>
              }
            </div>
          } @empty {
            <div class="carte vide">Aucun rendez-vous à venir.</div>
          }
        </div>

        @if (tdb(); as t) {
          <h3 class="titre-bloc">État des sources du tableau de bord</h3>
          <div class="sources">
            @for (s of sources(); track s.cle) {
              <div class="carte source"><span>{{ s.cle }}</span><sp-statut [valeur]="s.valeur" /></div>
            }
          </div>
          <p class="muted petit-texte">Agrégé par le service composite (Patients + Rendez-vous + Praticiens) le {{ horo(t.genereLe) }}.</p>
        }
      </section>

      <aside class="panneau">
        @if (tdb()?.patient; as p) {
          <div class="profil-carte">
            <sp-avatar [prenom]="p.prenom" [nom]="p.nom" [taille]="84" />
            <h3>{{ p.prenom }} {{ p.nom }}</h3>
            <p class="muted">Patient · {{ p.matricule }}</p>
            <sp-statut [valeur]="p.statut" />
            <dl>
              <dt>Naissance</dt><dd>{{ p.dateNaissance }}</dd>
              <dt>Téléphone</dt><dd>{{ p.telephone || '—' }}</dd>
              <dt>Courriel</dt><dd>{{ p.courriel }}</dd>
            </dl>
          </div>
        }
        <sp-agenda [evenements]="agenda()" [(jour)]="jourAgenda" />
        <a class="btn contour plein" routerLink="/patient/historique">Tout l'historique</a>
      </aside>
    </div>
  `,
})
export class EspacePatient implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);

  protected readonly tdb = signal<TableauDeBord | null>(null);
  private readonly mesRdv = signal<RendezVous[]>([]);
  protected jourAgenda = signal(aujourdhui());

  protected readonly jour = jourLisible;
  protected readonly heure = heureCourte;
  protected readonly horo = horodatage;

  protected readonly sources = computed(() =>
    Object.entries(this.tdb()?.sources ?? {}).map(([cle, valeur]) => ({ cle, valeur })),
  );

  protected readonly agenda = computed<EvenementAgenda[]>(() =>
    (this.tdb()?.prochainsRendezVous ?? [])
      .filter((e) => e.creneau)
      .map((e) => ({
        date: e.creneau!.date,
        heure: heureCourte(e.creneau!.heure),
        titre: `Dr ${e.praticien?.nom ?? ''}`,
        detail: e.praticien?.specialite ?? '',
        statut: e.statut,
      })),
  );

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    const id = this.auth.session()?.patientId;
    if (!id) return;
    forkJoin({ tdb: this.api.tableauDeBord(id), rdv: this.api.rendezVous({ patientId: id }) }).subscribe({
      next: ({ tdb, rdv }) => {
        this.tdb.set(tdb);
        this.mesRdv.set(rdv);
        const premier = tdb.prochainsRendezVous.find((e) => e.creneau)?.creneau?.date;
        if (premier) this.jourAgenda.set(premier);
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected idDe(reference: string): number | null {
    const r = this.mesRdv().find((x) => x.reference === reference && x.statut === 'CONFIRME');
    return r ? r.id : null;
  }

  protected annuler(id: number, reference: string): void {
    if (!confirm(`Annuler le rendez-vous ${reference} ?`)) return;
    this.api.annuler(id).subscribe({
      next: () => {
        this.toast.succes(`Rendez-vous ${reference} annulé`);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
