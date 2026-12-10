import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { Role } from './models';

/** Autorise la route au seul rôle indiqué ; sinon renvoie vers l'accueil du rôle courant. */
export function roleGuard(role: Role): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.connecte()) return router.parseUrl('/connexion');
    return auth.role() === role ? true : router.parseUrl(auth.accueil());
  };
}

/** Page de connexion : inutile si déjà connecté. */
export const inviteGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.connecte() ? inject(Router).parseUrl(auth.accueil()) : true;
};
