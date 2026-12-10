import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { messageErreur } from '../core/auth.interceptor';

interface CompteDemo {
  identifiant: string;
  libelle: string;
  role: string;
}

/** Connexion via la passerelle (POST /api/auth/login → JWT). */
@Component({
  selector: 'sp-login',
  imports: [FormsModule],
  template: `
    <div class="login-fond">
      <div class="login-carte">
        <section class="login-intro">
          <div class="logo"><span class="logo-marque"><i></i><i></i></span><span>SantéPlus</span></div>
          <h1>Les rendez-vous du centre, organisés d'un coup d'œil.</h1>
          <p>Secrétariat et patients passent par la même passerelle API : authentification, routage et limite de débit sur la réservation.</p>
          <div class="login-tuiles">
            <div class="kpi jaune"><span>Patients</span><b>2</b></div>
            <div class="kpi bleu"><span>Praticiens</span><b>2</b></div>
            <div class="kpi lilas"><span>Créneaux</span><b>3</b></div>
          </div>
        </section>

        <section class="login-form">
          <h2>Connexion</h2>
          <p class="muted">Données entièrement fictives — mot de passe de démonstration : <code>demo</code></p>

          <form (ngSubmit)="connecter()" #f="ngForm">
            <label>Identifiant
              <input name="identifiant" [(ngModel)]="identifiant" required autocomplete="username" placeholder="secretariat ou courriel patient" />
            </label>
            <label>Mot de passe
              <input name="motDePasse" type="password" [(ngModel)]="motDePasse" required autocomplete="current-password" />
            </label>
            @if (erreur()) {
              <div class="alerte ko">{{ erreur() }}</div>
            }
            <button class="btn sombre plein" type="submit" [disabled]="enCours() || f.invalid">
              {{ enCours() ? 'Connexion…' : 'Se connecter' }}
            </button>
          </form>

          <h4>Comptes de démonstration</h4>
          <div class="comptes">
            @for (c of comptes; track c.identifiant) {
              <button type="button" class="compte" (click)="choisir(c)">
                <strong>{{ c.libelle }}</strong><small>{{ c.identifiant }} · {{ c.role }}</small>
              </button>
            }
          </div>
        </section>
      </div>
    </div>
  `,
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected identifiant = '';
  protected motDePasse = '';
  protected readonly erreur = signal('');
  protected readonly enCours = signal(false);

  protected readonly comptes: CompteDemo[] = [
    { identifiant: 'secretariat', libelle: 'Secrétariat', role: 'accès complet' },
    { identifiant: 'alice.dupont@example.fr', libelle: 'Alice Dupont', role: 'patiente' },
    { identifiant: 'karim.benali@example.fr', libelle: 'Karim Benali', role: 'patient' },
    { identifiant: 'lea.moreau@example.fr', libelle: 'Léa Moreau', role: 'inactive → refus' },
  ];

  protected choisir(c: CompteDemo): void {
    this.identifiant = c.identifiant;
    this.motDePasse = 'demo';
    this.connecter();
  }

  protected connecter(): void {
    this.erreur.set('');
    this.enCours.set(true);
    this.auth.login(this.identifiant.trim(), this.motDePasse).subscribe({
      next: () => {
        this.enCours.set(false);
        this.router.navigateByUrl(this.auth.accueil());
      },
      error: (e) => {
        this.enCours.set(false);
        this.erreur.set(messageErreur(e));
      },
    });
  }
}
