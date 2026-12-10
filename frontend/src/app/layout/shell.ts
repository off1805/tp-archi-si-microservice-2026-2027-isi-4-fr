import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { ToastService } from '../core/toast.service';
import { Avatar } from '../shared/ui';

interface Lien {
  chemin: string;
  libelle: string;
  icone: string;
  exact?: boolean;
}

const LIENS_SECRETARIAT: Lien[] = [
  { chemin: '/secretariat', libelle: 'Accueil', icone: '⌂', exact: true },
  { chemin: '/secretariat/rendez-vous', libelle: 'Rendez-vous', icone: '◷' },
  { chemin: '/secretariat/patients', libelle: 'Patients', icone: '☺' },
  { chemin: '/secretariat/praticiens', libelle: 'Praticiens', icone: '✚' },
  { chemin: '/secretariat/notifications', libelle: 'Notifications', icone: '✉' },
];

const LIENS_PATIENT: Lien[] = [
  { chemin: '/patient', libelle: 'Mon espace', icone: '⌂', exact: true },
  { chemin: '/patient/reserver', libelle: 'Prendre rendez-vous', icone: '◷' },
  { chemin: '/patient/historique', libelle: 'Historique', icone: '☰' },
];

/** Cadre commun : barre latérale (navigation par rôle) + zone de contenu. */
@Component({
  selector: 'sp-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Avatar],
  template: `
    <div class="app">
      <aside class="sidebar">
        <div class="logo">
          <span class="logo-marque"><i></i><i></i></span>
          <span>SantéPlus</span>
        </div>

        <nav>
          @for (l of liens(); track l.chemin) {
            <a
              [routerLink]="l.chemin"
              routerLinkActive="actif"
              [routerLinkActiveOptions]="{ exact: !!l.exact }"
              ><span class="ico">{{ l.icone }}</span>{{ l.libelle }}</a
            >
          }
        </nav>

        <div class="sidebar-bas">
          <div class="profil">
            <sp-avatar [prenom]="prenom()" [nom]="nomFamille()" [taille]="40" />
            <div>
              <strong>{{ session()?.nom }}</strong>
              <small>{{ auth.estSecretariat() ? 'Secrétariat' : 'Espace patient' }}</small>
            </div>
          </div>
          <button class="btn sombre plein" (click)="auth.logout()">Se déconnecter</button>
        </div>
      </aside>

      <main class="contenu">
        <router-outlet />
      </main>
    </div>

    <div class="toasts">
      @for (t of toasts.toasts(); track t.id) {
        <div class="toast" [class]="'toast ' + t.type" (click)="toasts.fermer(t.id)">{{ t.texte }}</div>
      }
    </div>
  `,
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly toasts = inject(ToastService);
  protected readonly session = this.auth.session;
  protected readonly liens = computed(() => (this.auth.estSecretariat() ? LIENS_SECRETARIAT : LIENS_PATIENT));
  protected readonly prenom = computed(() => this.session()?.nom.split(' ')[0] ?? '');
  protected readonly nomFamille = computed(() => this.session()?.nom.split(' ').slice(1).join(' ') ?? '');
}
