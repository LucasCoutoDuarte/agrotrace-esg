import { Routes } from '@angular/router';
import { requireAdmin, requireLogin } from './core/session';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'lotes' },
  {
    path: 'lotes',
    canActivate: [requireLogin],
    title: 'Lotes | AgroTrace ESG',
    loadComponent: () => import('./pages/lots').then((m) => m.LotsPage),
  },
  {
    path: 'lotes/novo',
    canActivate: [requireLogin],
    title: 'Novo lote | AgroTrace ESG',
    loadComponent: () => import('./pages/new-lot').then((m) => m.NewLotPage),
  },
  {
    path: 'lotes/:lotId',
    canActivate: [requireLogin],
    title: 'Trilha do lote | AgroTrace ESG',
    loadComponent: () => import('./pages/lot').then((m) => m.LotPage),
  },
  {
    path: 'certificados',
    title: 'Certificados | AgroTrace ESG',
    loadComponent: () => import('./pages/certificate').then((m) => m.CertificatePage),
  },
  {
    path: 'certificados/:code',
    title: 'Certificado | AgroTrace ESG',
    loadComponent: () => import('./pages/certificate').then((m) => m.CertificatePage),
  },
  {
    path: 'nfe',
    canActivate: [requireLogin],
    title: 'NF-e | AgroTrace ESG',
    loadComponent: () => import('./pages/nfe').then((m) => m.NfePage),
  },
  {
    path: 'entrar',
    title: 'Entrar | AgroTrace ESG',
    loadComponent: () => import('./pages/login').then((m) => m.LoginPage),
  },
  {
    path: 'conta',
    canActivate: [requireLogin],
    title: 'Trocar senha | AgroTrace ESG',
    loadComponent: () => import('./pages/account').then((m) => m.AccountPage),
  },
  {
    path: 'usuarios',
    canActivate: [requireLogin, requireAdmin],
    title: 'Usuários | AgroTrace ESG',
    loadComponent: () => import('./pages/users').then((m) => m.UsersPage),
  },
  { path: '**', redirectTo: 'lotes' },
];
