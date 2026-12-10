import { Component, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { ApiService } from '../../core/api.service';
import { messageErreur } from '../../core/auth.interceptor';
import { horodatage } from '../../core/format';
import { EmailEnvoye } from '../../core/models';

/** Journal des courriels simulés émis par le service Notifications (consommateur RabbitMQ). */
@Component({
  selector: 'sp-notifications',
  template: `
    <div class="page">
      <header class="entete">
        <div>
          <h1>Notifications</h1>
          <p class="muted">Courriels simulés et pushs FCM émis à la consommation des évènements RendezVousConfirme / RendezVousAnnule.</p>
        </div>
        <button class="rond" title="Actualiser" (click)="charger()">↻</button>
      </header>

      @if (erreur()) {
        <div class="alerte ko">
          {{ erreur() }} — le service Notifications est peut-être arrêté : les évènements restent en attente dans la file
          <code>notification.rendez-vous</code> et seront traités à son redémarrage.
        </div>
      }

      <div class="liste">
        @for (m of journal(); track m.id) {
          <article class="carte message">
            <span class="message-ico" [class.ko]="m.typeEvent.includes('ANNULE')">{{ m.typeEvent.includes('ANNULE') ? '✕' : '✓' }}</span>
            <div class="grow">
              <div class="ligne-haut">
                <strong>{{ m.sujet }}</strong>
                <small class="muted">{{ horo(m.envoyeLe) }}</small>
              </div>
              <small class="muted">À : {{ m.destinataire }} · {{ m.typeEvent }}</small>
              <p>{{ m.corps }}</p>
            </div>
          </article>
        } @empty {
          @if (!erreur()) {
            <div class="carte vide">Aucune notification envoyée pour l'instant.</div>
          }
        }
      </div>
      <p class="muted petit-texte">Actualisation automatique toutes les 5 secondes.</p>
    </div>
  `,
})
export class NotificationsPage implements OnInit, OnDestroy {
  private readonly api = inject(ApiService);
  protected readonly journal = signal<EmailEnvoye[]>([]);
  protected readonly erreur = signal('');
  protected readonly horo = horodatage;
  private minuterie?: ReturnType<typeof setInterval>;

  ngOnInit(): void {
    this.charger();
    this.minuterie = setInterval(() => this.charger(), 5000);
  }

  ngOnDestroy(): void {
    clearInterval(this.minuterie);
  }

  protected charger(): void {
    this.api.journalNotifications().subscribe({
      next: (l) => {
        this.journal.set(l);
        this.erreur.set('');
      },
      error: (e) => this.erreur.set(messageErreur(e)),
    });
  }
}
