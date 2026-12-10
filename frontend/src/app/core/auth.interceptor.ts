import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Ajoute le jeton Bearer à chaque appel /api et déconnecte sur 401. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const estLogin = req.url.includes('/api/auth/login');
  const token = estLogin ? null : auth.token();
  const requete = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(requete).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status === 401 && !estLogin) {
        auth.logout();
      }
      return throwError(() => err);
    }),
  );
};

/** Message lisible depuis l'enveloppe d'erreur commune {timestamp,status,error,message,path}. */
export function messageErreur(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const corps = err.error as { message?: string } | null;
    if (corps && typeof corps === 'object' && corps.message) return corps.message;
    if (err.status === 0) return 'Passerelle injoignable — les services sont-ils démarrés ?';
    if (err.status === 503) return 'Service momentanément indisponible (503)';
    return `Erreur HTTP ${err.status}`;
  }
  return 'Erreur inattendue';
}
