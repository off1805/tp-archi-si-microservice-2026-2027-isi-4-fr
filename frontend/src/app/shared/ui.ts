import { Component, computed, input, model } from '@angular/core';
import { EvenementAgenda } from '../core/models';
import { aujourdhui, initiales, isoJour, jourLisible, lundi, teinte } from '../core/format';

/** Pastille ronde avec initiales colorées. */
@Component({
  selector: 'sp-avatar',
  template: `<span class="avatar" [style.background]="fond()" [style.width.px]="taille()" [style.height.px]="taille()">{{
    texte()
  }}</span>`,
})
export class Avatar {
  readonly prenom = input<string | null | undefined>('');
  readonly nom = input<string | null | undefined>('');
  readonly taille = input(36);
  protected readonly texte = computed(() => initiales(this.prenom(), this.nom()));
  protected readonly fond = computed(() => teinte(`${this.prenom()}${this.nom()}`));
}

const LIBELLES: Record<string, { texte: string; classe: string; icone: string }> = {
  CONFIRME: { texte: 'Confirmé', classe: 'ok', icone: '✓' },
  ANNULE: { texte: 'Annulé', classe: 'ko', icone: '✕' },
  LIBRE: { texte: 'Libre', classe: 'info', icone: '○' },
  RESERVE: { texte: 'Réservé', classe: 'attente', icone: '●' },
  ACTIF: { texte: 'Actif', classe: 'ok', icone: '✓' },
  INACTIF: { texte: 'Inactif', classe: 'ko', icone: '✕' },
  OK: { texte: 'OK', classe: 'ok', icone: '✓' },
  DEGRADE: { texte: 'Dégradé', classe: 'attente', icone: '!' },
};

/** Statut sous forme de pastille (vert / orange / rouge), comme sur la maquette. */
@Component({
  selector: 'sp-statut',
  template: `<span class="pill" [class]="'pill ' + info().classe"
    ><i>{{ info().icone }}</i>{{ info().texte }}</span
  >`,
})
export class Statut {
  readonly valeur = input.required<string>();
  protected readonly info = computed(
    () => LIBELLES[this.valeur()] ?? { texte: this.valeur(), classe: 'info', icone: '•' },
  );
}

/** Panneau « Mon agenda » : bandeau de la semaine + évènements du jour choisi. */
@Component({
  selector: 'sp-agenda',
  template: `
    <div class="agenda-tete">
      <h3>{{ titre() }}</h3>
      <div class="nav-semaine">
        <button class="rond" (click)="decaler(-7)" aria-label="Semaine précédente">‹</button>
        <button class="rond" (click)="decaler(7)" aria-label="Semaine suivante">›</button>
      </div>
    </div>
    <div class="semaine">
      @for (j of jours(); track j.iso) {
        <button class="jour" [class.actif]="j.iso === jour()" [class.marque]="j.marque" (click)="jour.set(j.iso)">
          <span>{{ j.nom }}</span><b>{{ j.num }}</b>
        </button>
      }
    </div>
    <p class="jour-libelle">{{ libelleJour() }}</p>
    <div class="agenda-liste">
      @for (e of duJour(); track $index) {
        <div class="agenda-item">
          <div>
            <strong>{{ e.titre }}</strong>
            <small>{{ e.heure }} · {{ e.detail }}</small>
          </div>
          @if (e.statut) {
            <sp-statut [valeur]="e.statut" />
          }
        </div>
      } @empty {
        <div class="agenda-vide">Rien de prévu ce jour-là.</div>
      }
    </div>
  `,
  imports: [Statut],
})
export class Agenda {
  readonly titre = input('Mon agenda');
  readonly evenements = input<EvenementAgenda[]>([]);
  readonly jour = model<string>(aujourdhui());

  protected readonly jours = computed(() => {
    const debut = lundi(this.jour());
    const dates = new Set(this.evenements().map((e) => e.date));
    return Array.from({ length: 7 }, (_, i) => {
      const d = new Date(debut);
      d.setDate(debut.getDate() + i);
      const iso = isoJour(d);
      return { iso, num: d.getDate(), nom: ['Lu', 'Ma', 'Me', 'Je', 'Ve', 'Sa', 'Di'][i], marque: dates.has(iso) };
    });
  });

  protected readonly duJour = computed(() =>
    this.evenements()
      .filter((e) => e.date === this.jour())
      .sort((a, b) => a.heure.localeCompare(b.heure)),
  );

  protected readonly libelleJour = computed(() => jourLisible(this.jour()));

  protected decaler(nbJours: number): void {
    const d = new Date(lundi(this.jour()));
    d.setDate(d.getDate() + nbJours);
    this.jour.set(isoJour(d));
  }
}
