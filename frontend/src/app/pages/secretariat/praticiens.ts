import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { messageErreur } from '../../core/auth.interceptor';
import { aujourdhui, heureCourte, jourLisible, plage } from '../../core/format';
import { Creneau, Praticien, PraticienRequest } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Avatar, Statut } from '../../shared/ui';

const VIDE: PraticienRequest = {
  matricule: '',
  nom: '',
  prenom: '',
  specialite: '',
  siteConsultation: '',
  courriel: '',
  telephone: '',
  statut: 'ACTIF',
};

/** Praticiens, spécialités, sites de consultation et créneaux proposés. */
@Component({
  selector: 'sp-praticiens',
  imports: [FormsModule, Avatar, Statut],
  template: `
    <div class="page avec-panneau">
      <section class="principal">
        <header class="entete">
          <div>
            <h1>Praticiens</h1>
            <p class="muted">Fiches, spécialités, sites de consultation et créneaux proposés.</p>
          </div>
          <button class="btn sombre" (click)="nouveau()">+ Nouveau praticien</button>
        </header>

        <div class="grille-cartes">
          @for (p of praticiens(); track p.id) {
            <button class="carte praticien" [class.actif]="choisi()?.id === p.id" (click)="choisir(p)">
              <sp-avatar [prenom]="p.prenom" [nom]="p.nom" [taille]="52" />
              <strong>Dr {{ p.prenom }} {{ p.nom }}</strong>
              <small class="muted">{{ p.specialite }}</small>
              <span class="tag">{{ p.siteConsultation }}</span>
              <sp-statut [valeur]="p.statut" />
            </button>
          }
        </div>

        @if (choisi(); as p) {
          <h3 class="titre-bloc">Créneaux de Dr {{ p.prenom }} {{ p.nom }}</h3>
          <div class="carte bloc">
            <form class="form-ligne" (ngSubmit)="ajouterCreneau(p)">
              <input type="date" name="date" [(ngModel)]="creneau.date" required [min]="aujourdhui" />
              <input type="time" name="heure" [(ngModel)]="creneau.heure" required step="900" />
              <select name="duree" [(ngModel)]="creneau.dureeMin">
                <option [ngValue]="15">15 min</option>
                <option [ngValue]="30">30 min</option>
                <option [ngValue]="45">45 min</option>
                <option [ngValue]="60">60 min</option>
              </select>
              <button class="btn sombre petit" type="submit" [disabled]="!creneau.date || !creneau.heure">Ajouter le créneau</button>
              <button class="btn contour petit" type="button" (click)="editer(p)">Modifier la fiche</button>
            </form>
            <div class="creneaux">
              @for (c of creneaux(); track c.id) {
                <div class="creneau" [class.reserve]="c.statut === 'RESERVE'">
                  <small class="muted">#{{ c.id }} · {{ jour(c.date) }}</small>
                  <b>{{ plage(c.heure, c.dureeMin) }}</b>
                  <sp-statut [valeur]="c.statut" />
                </div>
              } @empty {
                <p class="muted">Aucun créneau proposé.</p>
              }
            </div>
          </div>
        }
      </section>

      <aside class="panneau">
        @if (ouvert()) {
          <h3>{{ edition() ? 'Modifier le praticien' : 'Nouveau praticien' }}</h3>
          <form class="form-pile" (ngSubmit)="enregistrer()" #f="ngForm">
            <label>Matricule <input name="matricule" [(ngModel)]="form.matricule" required pattern="PR-\\d+" placeholder="PR-3" /></label>
            <label>Prénom <input name="prenom" [(ngModel)]="form.prenom" required /></label>
            <label>Nom <input name="nom" [(ngModel)]="form.nom" required /></label>
            <label>Spécialité <input name="specialite" [(ngModel)]="form.specialite" required /></label>
            <label>Site de consultation <input name="site" [(ngModel)]="form.siteConsultation" required /></label>
            <label>Courriel <input name="courriel" type="email" [(ngModel)]="form.courriel" required email /></label>
            <label>Téléphone <input name="telephone" [(ngModel)]="form.telephone" /></label>
            <div class="form-actions">
              <button class="btn sombre" type="submit" [disabled]="f.invalid">Enregistrer</button>
              <button class="btn contour" type="button" (click)="ouvert.set(false)">Fermer</button>
            </div>
          </form>
        } @else if (choisi(); as p) {
          <div class="profil-carte">
            <sp-avatar [prenom]="p.prenom" [nom]="p.nom" [taille]="84" />
            <h3>Dr {{ p.prenom }} {{ p.nom }}</h3>
            <p class="muted">{{ p.specialite }}</p>
            <span class="tag">{{ p.siteConsultation }}</span>
            <dl>
              <dt>Courriel</dt><dd>{{ p.courriel }}</dd>
              <dt>Téléphone</dt><dd>{{ p.telephone || '—' }}</dd>
              <dt>Créneaux</dt><dd>{{ creneaux().length }} ({{ libres() }} libres)</dd>
            </dl>
          </div>
        } @else {
          <div class="panneau-vide"><p class="muted">Sélectionnez un praticien pour voir ses créneaux.</p></div>
        }
      </aside>
    </div>
  `,
})
export class PraticiensPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly toast = inject(ToastService);

  protected readonly praticiens = signal<Praticien[]>([]);
  protected readonly choisi = signal<Praticien | null>(null);
  protected readonly creneaux = signal<Creneau[]>([]);
  protected readonly edition = signal<Praticien | null>(null);
  protected readonly ouvert = signal(false);
  protected form: PraticienRequest = { ...VIDE };
  protected creneau = { date: '', heure: '', dureeMin: 30 };

  protected readonly aujourdhui = aujourdhui();
  protected readonly jour = jourLisible;
  protected readonly heure = heureCourte;
  protected readonly plage = plage;

  ngOnInit(): void {
    this.charger();
  }

  protected libres(): number {
    return this.creneaux().filter((c) => c.statut === 'LIBRE').length;
  }

  protected charger(): void {
    this.api.praticiens().subscribe({
      next: (l) => {
        this.praticiens.set(l);
        if (!this.choisi() && l.length) this.choisir(l[0]);
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected choisir(p: Praticien): void {
    this.choisi.set(p);
    this.ouvert.set(false);
    this.api.creneauxPraticien(p.id).subscribe({
      next: (l) => this.creneaux.set([...l].sort((a, b) => `${a.date}${a.heure}`.localeCompare(`${b.date}${b.heure}`))),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected ajouterCreneau(p: Praticien): void {
    this.api.creerCreneau(p.id, this.creneau).subscribe({
      next: (c) => {
        this.toast.succes(`Créneau #${c.id} ajouté`);
        this.creneau = { date: '', heure: '', dureeMin: 30 };
        this.choisir(p);
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected nouveau(): void {
    this.edition.set(null);
    this.form = { ...VIDE, matricule: `PR-${this.praticiens().length + 1}` };
    this.ouvert.set(true);
  }

  protected editer(p: Praticien): void {
    this.edition.set(p);
    const { id: _id, ...reste } = p;
    this.form = { ...reste };
    this.ouvert.set(true);
  }

  protected enregistrer(): void {
    const cible = this.edition();
    const appel = cible ? this.api.modifierPraticien(cible.id, this.form) : this.api.creerPraticien(this.form);
    appel.subscribe({
      next: (p) => {
        this.toast.succes(`Dr ${p.prenom} ${p.nom} enregistré`);
        this.ouvert.set(false);
        this.choisi.set(p);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
