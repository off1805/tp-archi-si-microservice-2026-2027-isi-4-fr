import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { messageErreur } from '../../core/auth.interceptor';
import { aujourdhui, jourLisible, plage } from '../../core/format';
import { Creneau } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Avatar } from '../../shared/ui';

/** Prise de rendez-vous par le patient lui-même (créneaux libres à venir). */
@Component({
  selector: 'sp-reserver',
  imports: [FormsModule, Avatar],
  template: `
    <div class="page">
      <header class="entete">
        <div>
          <h1>Prendre rendez-vous</h1>
          <p class="muted">Choisissez un créneau libre ; la confirmation vous est envoyée par courriel et notification mobile.</p>
        </div>
        <button class="rond" title="Actualiser" (click)="charger()">↻</button>
      </header>

      @for (g of groupes(); track g.date) {
        <h3 class="titre-bloc">{{ jour(g.date) }} <small class="muted">{{ g.date }}</small></h3>
        <div class="grille-cartes">
          @for (c of g.creneaux; track c.id) {
            <div class="carte creneau-choix" [class.actif]="choisi()?.id === c.id">
              <div class="ligne-haut">
                <b class="heure-grande">{{ plage(c.heure, c.dureeMin) }}</b>
                <span class="tag">{{ c.praticien.siteConsultation }}</span>
              </div>
              <div class="cellule-personne">
                <sp-avatar [prenom]="c.praticien.prenom" [nom]="c.praticien.nom" [taille]="34" />
                <div>
                  <strong>Dr {{ c.praticien.prenom }} {{ c.praticien.nom }}</strong>
                  <small class="muted">{{ c.praticien.specialite }}</small>
                </div>
              </div>
              @if (choisi()?.id === c.id) {
                <form class="form-pile" (ngSubmit)="reserver(c)">
                  <input name="motif" [(ngModel)]="motif" placeholder="Motif de la consultation" required maxlength="200" />
                  <div class="form-actions">
                    <button class="btn sombre petit" type="submit" [disabled]="!motif || enCours()">Confirmer</button>
                    <button class="btn contour petit" type="button" (click)="choisi.set(null)">Annuler</button>
                  </div>
                </form>
              } @else {
                <button class="btn contour petit plein" (click)="choisi.set(c); motif = ''">Choisir ce créneau</button>
              }
            </div>
          }
        </div>
      } @empty {
        <div class="carte vide">Aucun créneau libre pour le moment.</div>
      }
    </div>
  `,
})
export class ReserverPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly creneaux = signal<Creneau[]>([]);
  protected readonly choisi = signal<Creneau | null>(null);
  protected readonly enCours = signal(false);
  protected motif = '';

  protected readonly jour = jourLisible;
  protected readonly plage = plage;

  protected readonly groupes = computed(() => {
    const parDate = new Map<string, Creneau[]>();
    for (const c of [...this.creneaux()].sort((a, b) => `${a.date}${a.heure}`.localeCompare(`${b.date}${b.heure}`))) {
      parDate.set(c.date, [...(parDate.get(c.date) ?? []), c]);
    }
    return [...parDate].map(([date, creneaux]) => ({ date, creneaux }));
  });

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    this.api.creneaux('LIBRE', aujourdhui()).subscribe({
      next: (l) => this.creneaux.set(l),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected reserver(c: Creneau): void {
    const patientId = this.auth.session()?.patientId;
    if (!patientId) return;
    this.enCours.set(true);
    this.api.reserver({ patientId, creneauId: c.id, motif: this.motif }).subscribe({
      next: (r) => {
        this.enCours.set(false);
        this.toast.succes(`Rendez-vous ${r.reference} confirmé`);
        this.router.navigateByUrl('/patient');
      },
      error: (e) => {
        this.enCours.set(false);
        this.toast.erreur(messageErreur(e));
        this.charger();
      },
    });
  }
}
