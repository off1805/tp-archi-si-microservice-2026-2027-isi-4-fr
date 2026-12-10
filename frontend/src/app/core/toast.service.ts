import { Injectable, signal } from '@angular/core';

export interface Toast {
  id: number;
  type: 'succes' | 'erreur' | 'info';
  texte: string;
}

/** Notifications éphémères de l'interface. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private compteur = 0;
  readonly toasts = signal<Toast[]>([]);

  succes(texte: string): void {
    this.ajouter('succes', texte);
  }
  erreur(texte: string): void {
    this.ajouter('erreur', texte);
  }
  info(texte: string): void {
    this.ajouter('info', texte);
  }

  fermer(id: number): void {
    this.toasts.update((l) => l.filter((t) => t.id !== id));
  }

  private ajouter(type: Toast['type'], texte: string): void {
    const id = ++this.compteur;
    this.toasts.update((l) => [...l, { id, type, texte }]);
    setTimeout(() => this.fermer(id), 5000);
  }
}
