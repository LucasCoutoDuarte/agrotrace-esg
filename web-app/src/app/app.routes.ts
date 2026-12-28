import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'lotes' },
  {
    path: 'lotes',
    title: 'Lotes | AgroTrace ESG',
    loadComponent: () => import('./pages/lots').then((m) => m.LotsPage),
  },
  {
    path: 'lotes/novo',
    title: 'Novo lote | AgroTrace ESG',
    loadComponent: () => import('./pages/new-lot').then((m) => m.NewLotPage),
  },
  {
    path: 'lotes/:lotId',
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
    title: 'NF-e | AgroTrace ESG',
    loadComponent: () => import('./pages/nfe').then((m) => m.NfePage),
  },
  { path: '**', redirectTo: 'lotes' },
];
