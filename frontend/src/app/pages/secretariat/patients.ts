import { Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { messageErreur } from '../../core/auth.interceptor';
import { jourLisible } from '../../core/format';
import { Patient, PatientRequest, StatutPatient } from '../../core/models';
import { ToastService } from '../../core/toast.service';
import { Avatar, Statut } from '../../shared/ui';

const VIDE: PatientRequest = {
  matricule: '',
  nom: '',
  prenom: '',
  dateNaissance: '',
  telephone: '',
  courriel: '',
  statut: 'ACTIF',
};

/** Fiches administratives : création, mise à jour, statut actif / inactif. */
@Component({
  selector: 'sp-patients',
  imports: [FormsModule, Avatar, Statut],
  template: `
    <div class="page avec-panneau">
      <section class="principal">
        <header class="entete">
          <div>
            <h1>Patients</h1>
            <p class="muted">Fiches administratives — identité, contact et statut.</p>
          </div>
          <button class="btn sombre" (click)="nouveau()">+ Nouveau patient</button>
        </header>

        <div class="filtres">
          <input class="recherche" placeholder="Rechercher un nom, un courriel…" [(ngModel)]="q" (ngModelChange)="charger()" />
          <select [(ngModel)]="statut" (ngModelChange)="charger()">
            <option value="">Tous</option>
            <option value="ACTIF">Actifs</option>
            <option value="INACTIF">Inactifs</option>
          </select>
        </div>

        <div class="carte tableau">
          <table>
            <thead>
              <tr><th>Patient</th><th>Matricule</th><th>Naissance</th><th>Téléphone</th><th>Courriel</th><th>Statut</th><th></th></tr>
            </thead>
            <tbody>
              @for (p of patients(); track p.id) {
                <tr [class.selection]="edition()?.id === p.id">
                  <td>
                    <div class="cellule-personne">
                      <sp-avatar [prenom]="p.prenom" [nom]="p.nom" [taille]="30" />
                      <strong>{{ p.prenom }} {{ p.nom }}</strong>
                    </div>
                  </td>
                  <td><code>{{ p.matricule }}</code></td>
                  <td>{{ p.dateNaissance }}</td>
                  <td>{{ p.telephone }}</td>
                  <td>{{ p.courriel }}</td>
                  <td><sp-statut [valeur]="p.statut" /></td>
                  <td class="droite nowrap">
                    <button class="btn contour petit" (click)="editer(p)">Modifier</button>
                    <button class="btn contour petit" (click)="basculer(p)">
                      {{ p.statut === 'ACTIF' ? 'Désactiver' : 'Activer' }}
                    </button>
                  </td>
                </tr>
              } @empty {
                <tr><td colspan="7" class="vide">Aucun patient.</td></tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <aside class="panneau">
        @if (ouvert()) {
          <h3>{{ edition() ? 'Modifier la fiche' : 'Nouvelle fiche' }}</h3>
          <form class="form-pile" (ngSubmit)="enregistrer()" #f="ngForm">
            <label>Matricule <input name="matricule" [(ngModel)]="form.matricule" required pattern="P-\\d+" placeholder="P-4" /></label>
            <label>Prénom <input name="prenom" [(ngModel)]="form.prenom" required /></label>
            <label>Nom <input name="nom" [(ngModel)]="form.nom" required /></label>
            <label>Date de naissance <input name="dateNaissance" type="date" [(ngModel)]="form.dateNaissance" required /></label>
            <label>Téléphone <input name="telephone" [(ngModel)]="form.telephone" /></label>
            <label>Courriel <input name="courriel" type="email" [(ngModel)]="form.courriel" required email /></label>
            <label>Statut
              <select name="statut" [(ngModel)]="form.statut">
                <option value="ACTIF">Actif</option>
                <option value="INACTIF">Inactif</option>
              </select>
            </label>
            <div class="form-actions">
              <button class="btn sombre" type="submit" [disabled]="f.invalid">Enregistrer</button>
              <button class="btn contour" type="button" (click)="ouvert.set(false)">Fermer</button>
            </div>
          </form>
        } @else {
          <div class="panneau-vide">
            <div class="grand-chiffre">{{ patients().length }}</div>
            <p class="muted">fiches affichées</p>
            <p class="muted">Sélectionnez « Modifier » ou créez une nouvelle fiche. Un patient inactif ne peut ni se connecter ni réserver (HTTP 422).</p>
          </div>
        }
        <p class="muted petit-texte">Dernière mise à jour : {{ maj }}</p>
      </aside>
    </div>
  `,
})
export class PatientsPage implements OnInit {
  private readonly api = inject(ApiService);
  private readonly toast = inject(ToastService);

  protected readonly patients = signal<Patient[]>([]);
  protected readonly edition = signal<Patient | null>(null);
  protected readonly ouvert = signal(false);
  protected q = '';
  protected statut: StatutPatient | '' = '';
  protected form: PatientRequest = { ...VIDE };
  protected maj = jourLisible(new Date().toISOString());

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    this.api.patients(this.q, this.statut).subscribe({
      next: (l) => this.patients.set(l),
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected nouveau(): void {
    this.edition.set(null);
    this.form = { ...VIDE, matricule: `P-${this.patients().length + 1}` };
    this.ouvert.set(true);
  }

  protected editer(p: Patient): void {
    this.edition.set(p);
    const { id: _id, ...reste } = p;
    this.form = { ...reste };
    this.ouvert.set(true);
  }

  protected enregistrer(): void {
    const cible = this.edition();
    const appel = cible ? this.api.modifierPatient(cible.id, this.form) : this.api.creerPatient(this.form);
    appel.subscribe({
      next: (p) => {
        this.toast.succes(`Fiche ${p.prenom} ${p.nom} enregistrée`);
        this.ouvert.set(false);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }

  protected basculer(p: Patient): void {
    const statut: StatutPatient = p.statut === 'ACTIF' ? 'INACTIF' : 'ACTIF';
    this.api.changerStatutPatient(p.id, statut).subscribe({
      next: () => {
        this.toast.succes(`${p.prenom} ${p.nom} : ${statut.toLowerCase()}`);
        this.charger();
      },
      error: (e) => this.toast.erreur(messageErreur(e)),
    });
  }
}
