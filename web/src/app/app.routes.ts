import { Routes } from '@angular/router';
import { Catalogo } from './catalogo/catalogo';
import { requiereSesion } from './sesion/requiere-sesion.guard';

export const routes: Routes = [
  { path: '', component: Catalogo, title: 'Catálogo · CapyPedidos' },
  {
    path: 'pedidos',
    loadComponent: () => import('./pedidos/mis-pedidos').then((m) => m.MisPedidos),
    canActivate: [requiereSesion],
    title: 'Pedidos · CapyPedidos',
  },
  { path: '**', redirectTo: '' },
];
