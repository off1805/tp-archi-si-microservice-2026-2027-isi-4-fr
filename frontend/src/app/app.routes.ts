import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { AuthService } from './core/auth.service';
import { inviteGuard, roleGuard } from './core/guards';
import { Shell } from './layout/shell';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: () => inject(AuthService).accueil() },
  {
    path: 'connexion',
    canActivate: [inviteGuard],
    title: 'Connexion · SantéPlus',
    loadComponent: () => import('./pages/login').then((m) => m.Login),
  },
  {
    path: 'secretariat',
    component: Shell,
    canActivate: [roleGuard('SECRETARIAT')],
    children: [
      { path: '', title: 'Accueil · SantéPlus', loadComponent: () => import('./pages/secretariat/accueil').then((m) => m.AccueilSecretariat) },
      { path: 'rendez-vous', title: 'Rendez-vous · SantéPlus', loadComponent: () => import('./pages/secretariat/rendez-vous').then((m) => m.RendezVousPage) },
      { path: 'patients', title: 'Patients · SantéPlus', loadComponent: () => import('./pages/secretariat/patients').then((m) => m.PatientsPage) },
      { path: 'praticiens', title: 'Praticiens · SantéPlus', loadComponent: () => import('./pages/secretariat/praticiens').then((m) => m.PraticiensPage) },
      { path: 'notifications', title: 'Notifications · SantéPlus', loadComponent: () => import('./pages/secretariat/notifications').then((m) => m.NotificationsPage) },
    ],
  },
  {
    path: 'patient',
    component: Shell,
    canActivate: [roleGuard('PATIENT')],
    children: [
      { path: '', title: 'Mon espace · SantéPlus', loadComponent: () => import('./pages/patient/espace').then((m) => m.EspacePatient) },
      { path: 'reserver', title: 'Prendre rendez-vous · SantéPlus', loadComponent: () => import('./pages/patient/reserver').then((m) => m.ReserverPage) },
      { path: 'historique', title: 'Historique · SantéPlus', loadComponent: () => import('./pages/patient/historique').then((m) => m.HistoriquePage) },
    ],
  },
  { path: '**', redirectTo: '' },
];
