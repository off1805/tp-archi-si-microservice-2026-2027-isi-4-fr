import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';
import { Session } from './models';

const CLE = 'santeplus.session';

/** Session utilisateur : jeton JWT émis par la passerelle (POST /api/auth/login). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _session = signal<Session | null>(this.restaurer());

  readonly session = this._session.asReadonly();
  readonly connecte = computed(() => this._session() !== null);
  readonly role = computed(() => this._session()?.role ?? null);
  readonly estSecretariat = computed(() => this.role() === 'SECRETARIAT');
  readonly estPatient = computed(() => this.role() === 'PATIENT');

  login(identifiant: string, motDePasse: string): Observable<Session> {
    return this.http
      .post<Omit<Session, 'identifiant'>>('/api/auth/login', { identifiant, motDePasse })
      .pipe(
        map((r): Session => ({ ...r, identifiant })),
        tap((session) => {
          sessionStorage.setItem(CLE, JSON.stringify(session));
          this._session.set(session);
        }),
      );
  }

  logout(): void {
    sessionStorage.removeItem(CLE);
    this._session.set(null);
    this.router.navigateByUrl('/connexion');
  }

  token(): string | null {
    const s = this._session();
    if (s && new Date(s.expire).getTime() < Date.now()) {
      this.logout();
      return null;
    }
    return s?.token ?? null;
  }

  accueil(): string {
    return this.estSecretariat() ? '/secretariat' : this.estPatient() ? '/patient' : '/connexion';
  }

  private restaurer(): Session | null {
    try {
      const brut = sessionStorage.getItem(CLE);
      if (!brut) return null;
      const s = JSON.parse(brut) as Session;
      return new Date(s.expire).getTime() > Date.now() ? s : null;
    } catch {
      return null;
    }
  }
}
